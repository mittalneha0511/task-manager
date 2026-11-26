package app;

import api.ApiResponse;
import api.SimpleJson;
import api.TaskApi;
import event.AuditTrailListener;
import model.*;
import parser.ParserFactory;
import repository.InMemoryTaskRepository;
import service.TaskService;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

public final class TestRunner {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-01-31T00:00:00Z"), ZoneOffset.UTC);
    private static final InMemoryTaskRepository REPOSITORY = InMemoryTaskRepository.getInstance();
    private static final TaskRequest REQUEST = request("Plan trip", "2026-02-15");
    private static final String PARSED = """
            {"title":"Pay rent","description":"Send rent","dueDate":"2026-02-01","recurrence":"MONTHLY"}
            """;
    private int passed;
    private int failed;

    public static void main(String[] args) {
        var runner = new TestRunner();
        runner.run();
        System.out.printf("%d passed, %d failed%n", runner.passed, runner.failed);
        if (runner.failed != 0) System.exit(1);
    }

    private void run() {
        test("CRUD, observer removal, and cascaded deletion", () -> {
            var service = service(ParserFactory.fromEnvironment(true));
            var api = new TaskApi(service);
            var audit = new AuditTrailListener();
            service.addListener(audit);
            int id = id(status(api.createTask(REQUEST, null), 201));
            ApiResponse original = status(api.getTask(id), 200);
            int child = id(status(api.createSubtask(id, REQUEST), 201));
            equal(id, body(api.getTask(child)).get("parentId"));
            equal(1, ((List<?>) status(api.listSubtasks(id), 200).body()).size());
            var updated = status(api.updateTask(id, new TaskRequest("Plan trip", "Done", "true", null, null)), 200);
            equal(true, body(updated).get("completed"));
            equal(body(original).get("createdAt"), body(updated).get("createdAt"));
            equal("MEDIUM", body(updated).get("priority"));
            equal(1, audit.count("updated"));
            equal(1, audit.count("completed"));
            status(api.deleteTask(id), 200);
            equal(2, audit.count("deleted"));
            error(api.getTask(child), 404, "NOT_FOUND");
            service.removeListener(audit);
            status(api.createTask(REQUEST, null), 201);
            equal(2, audit.count("created"));
        });

        test("Validation aggregates fields and handles leap days", () -> {
            var api = offline();
            var invalid = new TaskRequest(" ", "", "TRUE", "2026-02-30", "urgent");
            var error = error(api.createTask(invalid, null), 400, "VALIDATION_ERROR");
            var details = (List<?>) error.get("details");
            equal(5, details.size());
            error(api.createTask(request("Plan", "2025-02-29"), null), 400, "VALIDATION_ERROR");
            status(api.createTask(request("Plan", "2024-02-29"), null), 201);
            error(api.createTask(null, null), 400, "VALIDATION_ERROR");
            error(api.createTaskFromText(" ", null), 400, "VALIDATION_ERROR");
        });

        test("Unknown IDs, invalid priority, and nested tasks", () -> {
            var api = offline();
            for (ApiResponse response : List.of(api.getTask(-1), api.updateTask(-1, REQUEST), api.deleteTask(-1),
                    api.createSubtask(-1, REQUEST), api.listSubtasks(-1), api.breakDownTask(-1, null))) {
                error(response, 404, "NOT_FOUND");
            }
            error(api.listByPriority("high"), 400, "VALIDATION_ERROR");
            int parent = id(api.createTask(REQUEST, null));
            int child = id(api.createSubtask(parent, REQUEST));
            error(api.createSubtask(child, REQUEST), 400, "VALIDATION_ERROR");
            error(api.breakDownTask(child, null), 400, "VALIDATION_ERROR");
        });

        test("Create retry, conflicting input, and failed-key reuse", () -> {
            var api = offline();
            error(api.createTask(null, "manual"), 400, "VALIDATION_ERROR");
            var created = status(api.createTask(REQUEST, "manual"), 201);
            equal(created, api.createTask(REQUEST, "manual"));
            equal(1, REPOSITORY.findAll().size());
            error(api.createTask(request("Other", null), "manual"), 422, "IDEMPOTENCY_CONFLICT");
            error(api.createTaskFromText("Other", "manual"), 422, "IDEMPOTENCY_CONFLICT");
        });

        test("Model creation uses today's date and retries without calling again", () -> {
            var fake = new FakeLlmClient(PARSED);
            var api = new TaskApi(service(ParserFactory.withClient(fake)));
            var response = status(api.createTaskFromText("Pay rent tomorrow", "parse"), 201);
            equal(response, api.createTaskFromText("Pay rent tomorrow", "parse"));
            equal("2026-02-01", body(response).get("dueDate"));
            equal("MONTHLY", body(response).get("recurrence"));
            equal(true, fake.prompt().contains("2026-01-31"));
            equal(1, fake.calls());
            equal(1, REPOSITORY.findAll().size());
        });

        test("Faulty task responses save nothing and leave the key available", () -> {
            for (String bad : Arrays.asList(PARSED.replace("Pay rent", ""), PARSED.replace("02-01", "02-30"),
                    PARSED.replace("\"Pay rent\"", "42"), "{", null)) {
                var api = new TaskApi(service(ParserFactory.withClient(new FaultyLlmClient(bad))));
                error(api.createTaskFromText("Pay rent", "recover"), 502, "BAD_GATEWAY");
                equal(0, REPOSITORY.findAll().size());
            }
            var api = new TaskApi(service(ParserFactory.withClient(new FakeLlmClient(PARSED))));
            status(api.createTaskFromText("Pay rent", "recover"), 201);
        });

        test("Breakdown is validated before saving and replays the whole batch", () -> {
            int parent = id(offline().createTask(REQUEST, null));
            for (String bad : Arrays.asList("Book|Book travel\nPack|", "one|two|three", " ", null)) {
                var api = new TaskApi(service(ParserFactory.withClient(new FaultyLlmClient(bad))));
                error(api.breakDownTask(parent, "steps"), 502, "BAD_GATEWAY");
                equal(1, REPOSITORY.findAll().size());
            }
            var fake = new FakeLlmClient("Book|Book travel\nPack|Pack bags");
            var api = new TaskApi(service(ParserFactory.withClient(fake)));
            var result = status(api.breakDownTask(parent, "steps"), 201);
            equal(result, api.breakDownTask(parent, "steps"));
            equal(1, fake.calls());
            equal(2, ((List<?>) result.body()).size());
            equal(3, REPOSITORY.findAll().size());
        });

        test("Offline parsing supports tomorrow and monthly first-day recurrence", () -> {
            var api = offline();
            equal("2026-02-01", body(status(api.createTaskFromText("Call tomorrow", null), 201)).get("dueDate"));
            var rent = body(status(api.createTaskFromText("Pay on the 1st of every month", null), 201));
            equal("2026-02-01", rent.get("dueDate"));
            equal("MONTHLY ON DAY 1", rent.get("recurrence"));
            var otherDay = body(status(api.createTaskFromText("Pay on the 21st of every month", null), 201));
            equal(null, otherDay.get("dueDate"));
            equal("MONTHLY", otherDay.get("recurrence"));
        });

        test("Filter, search, sort and paginate together", () -> {
            var api = offline();
            api.createTask(request("Trip earlier", "2026-02-01"), null);
            var later = api.createTask(request("Trip later", "2026-02-02"), null);
            api.createTask(request("Trip no date", null), null);
            api.createTask(new TaskRequest("Trip low", "Detail", "false", null, "LOW"), null);
            api.createTask(new TaskRequest("Trip done", "Detail", "true", null, "HIGH"), null);
            api.createTask(request("Other", null), null);
            var builder = new TaskQuery.Builder().filter(new CompletedFilter(false))
                    .filter(new PriorityFilter(Priority.HIGH)).filter(new SearchFilter("TRIP"))
                    .sortBy(new SortByDueDate()).order("desc").pageSize(1);
            var first = body(status(api.listTasks(builder.build()), 200));
            equal(3, first.get("total"));
            equal(List.of(later.body()), first.get("tasks"));
            equal(List.of(), body(api.listTasks(builder.page(Integer.MAX_VALUE).build())).get("tasks"));
            error(api.listTasks(builder.page(0).pageSize(-1).order("bad").build()), 400, "VALIDATION_ERROR");
            equal(5, ((List<?>) status(api.listByPriority("HIGH"), 200).body()).size());
        });

        test("Concurrent identical requests make one provider call", () -> {
            var fake = new FakeLlmClient(PARSED);
            var api = new TaskApi(service(ParserFactory.withClient(fake)));
            var pool = Executors.newFixedThreadPool(4);
            try {
                var jobs = IntStream.range(0, 8).mapToObj(i ->
                        pool.submit(() -> api.createTaskFromText("Pay rent", "concurrent"))).toList();
                var first = status(jobs.get(0).get(), 201);
                for (var job : jobs) equal(first, job.get());
                equal(1, fake.calls());
                equal(1, REPOSITORY.findAll().size());
            } finally {
                pool.shutdownNow();
            }
        });

        test("Provider unavailability and unexpected errors share the error envelope", () -> {
            var unavailable = ParserFactory.withClient(prompt -> {
                throw new exception.ServiceUnavailableException("Unavailable");
            });
            var api = new TaskApi(service(unavailable));
            error(api.createTaskFromText("Pay rent", null), 503, "SERVICE_UNAVAILABLE");
            int parent = id(api.createTask(REQUEST, null));
            error(api.breakDownTask(parent, null), 503, "SERVICE_UNAVAILABLE");
            var brokenQuery = new TaskQuery.Builder().filter(task -> { throw new IllegalStateException(); }).build();
            error(api.listTasks(brokenQuery), 500, "INTERNAL_ERROR");
        });

        test("JSON response round-trips control characters and quotes", () -> {
            var api = offline();
            String title = "Quote \" and newline\n";
            var response = status(api.createTask(request(title, null), null), 201);
            Map<?, ?> decoded = (Map<?, ?>) SimpleJson.parse(response.toJson());
            equal(title, decoded.get("title"));
        });
    }

    @FunctionalInterface
    private interface Check { void run() throws Exception; }

    private void test(String label, Check check) {
        REPOSITORY.findAll().forEach(task -> REPOSITORY.delete(task.getId()));
        try {
            check.run();
            passed++;
            System.out.println("PASS " + label);
        } catch (Exception | AssertionError e) {
            failed++;
            System.out.println("FAIL " + label + " — " + e);
        }
    }

    private static TaskRequest request(String title, String date) {
        return new TaskRequest(title, "Detail", "false", date, "HIGH");
    }

    private static TaskService service(ParserFactory.Strategies strategies) {
        return new TaskService(REPOSITORY, strategies.parser(), strategies.breakdown(), CLOCK);
    }

    private static TaskApi offline() { return new TaskApi(service(ParserFactory.fromEnvironment(true))); }
    private static int id(ApiResponse response) { return (Integer) body(response).get("id"); }
    private static Map<?, ?> body(ApiResponse response) { return (Map<?, ?>) response.body(); }

    private static ApiResponse status(ApiResponse response, int expected) {
        if (response.statusCode() != expected) throw new AssertionError("Expected " + expected + ", got " + response);
        return response;
    }

    private static Map<?, ?> error(ApiResponse response, int expected, String code) {
        var envelope = body(status(response, expected));
        equal(Set.of("error"), envelope.keySet());
        var error = (Map<?, ?>) envelope.get("error");
        equal(Set.of("code", "message", "details"), error.keySet());
        equal(code, error.get("code"));
        equal(true, error.get("message") instanceof String && error.get("details") instanceof List);
        return error;
    }

    private static void equal(Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError("Expected " + expected + ", got " + actual);
        }
    }
}
