package app;

import api.ApiResponse;
import api.TaskApi;
import event.AuditTrailListener;
import event.ConsoleLogListener;
import model.*;
import parser.ParserFactory;
import repository.InMemoryTaskRepository;
import service.TaskService;

import java.time.Clock;
import java.util.Arrays;

public final class Main {
    public static void main(String[] args) {
        System.out.println("Task Manager started");
        boolean offline = Arrays.asList(args).contains("--offline");
        var strategies = ParserFactory.fromEnvironment(offline);
        var repository = InMemoryTaskRepository.getInstance();
        var service = new TaskService(repository, strategies.parser(), strategies.breakdown(), Clock.systemDefaultZone());
        var api = new TaskApi(service);
        var audit = new AuditTrailListener();
        var console = new ConsoleLogListener();
        service.addListener(console);
        service.addListener(audit);

        var request = new TaskRequest("Plan trip", "Book travel and pack bags", "false", "2027-05-01", "HIGH");
        print("createTask(request, \"trip\")", api.createTask(request, "trip"));
        print("createTask(request, \"trip\") retry", api.createTask(request, "trip"));
        printRepository("Repository after retry", repository);
        print("getTask(1)", api.getTask(1));
        var invalid = new TaskRequest("", "Book travel", "false", null, null);
        print("createTask(invalid, null)", api.createTask(invalid, null));

        String text = "Remind me to pay rent on the 1st of every month";
        print("createTaskFromText(text, \"rent\")", api.createTaskFromText(text, "rent"));
        var child = new TaskRequest("Check passport", "Check its expiry date", "false", null, "LOW");
        print("createSubtask(1, child)", api.createSubtask(1, child));
        print("breakDownTask(1, \"trip-steps\")", api.breakDownTask(1, "trip-steps"));
        print("listSubtasks(1)", api.listSubtasks(1));
        print("listByPriority(\"HIGH\")", api.listByPriority("HIGH"));

        var query = new TaskQuery.Builder().filter(new CompletedFilter(false))
                .filter(new PriorityFilter(Priority.HIGH)).filter(new SearchFilter("TRIP"))
                .sortBy(new SortByDueDate()).order("desc").page(1).pageSize(1).build();
        print("listTasks(query)", api.listTasks(query));

        int updatedBefore = audit.count("updated");
        service.removeListener(audit);
        var done = new TaskRequest(request.title(), request.description(), "true", request.dueDate(), request.priority());
        print("updateTask(1, done)", api.updateTask(1, done));
        System.out.printf("Audit update count after removal: %d -> %d%n", updatedBefore, audit.count("updated"));

        printRepository("Repository before cascade", repository);
        print("deleteTask(1)", api.deleteTask(1));
        printRepository("Repository after cascade", repository);
    }

    private static void print(String call, ApiResponse response) {
        System.out.println(call + " -> " + response);
    }

    private static void printRepository(String label, InMemoryTaskRepository repository) {
        var ids = repository.findAll().stream().map(task -> task.getId() + " parent=" + task.getParentId()).toList();
        System.out.println(label + " -> " + ids);
    }
}
