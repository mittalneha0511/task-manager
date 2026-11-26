package api;

import exception.ApiException;
import model.Task;
import model.TaskQuery;
import model.TaskRequest;
import repository.IdempotencyStore;
import service.TaskService;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class TaskApi {
    private record RequestFingerprint(String operation, Object argument) {}

    private final TaskService service;
    private final IdempotencyStore idempotency = IdempotencyStore.getInstance();

    public TaskApi(TaskService service) { this.service = service; }

    public ApiResponse createTask(TaskRequest request, String idempotencyKey) {
        return safe(() -> idempotency.execute(idempotencyKey, new RequestFingerprint("create", request),
                () -> new ApiResponse(201, body(service.createTask(request)))));
    }

    public ApiResponse getTask(int id) {
        return safe(() -> new ApiResponse(200, body(service.getTask(id))));
    }

    public ApiResponse listTasks(TaskQuery query) {
        return safe(() -> {
            var page = service.listTasks(query);
            return new ApiResponse(200, Map.of("tasks", bodies(page.tasks()), "page", page.page(),
                    "pageSize", page.pageSize(), "total", page.total()));
        });
    }

    public ApiResponse updateTask(int id, TaskRequest request) {
        return safe(() -> new ApiResponse(200, body(service.updateTask(id, request))));
    }

    public ApiResponse deleteTask(int id) {
        return safe(() -> new ApiResponse(200, body(service.deleteTask(id))));
    }

    public ApiResponse createTaskFromText(String text, String idempotencyKey) {
        return safe(() -> idempotency.execute(idempotencyKey, new RequestFingerprint("parse", text),
                () -> new ApiResponse(201, body(service.createTaskFromText(text)))));
    }

    public ApiResponse createSubtask(int parentId, TaskRequest request) {
        return safe(() -> new ApiResponse(201, body(service.createSubtask(parentId, request))));
    }

    public ApiResponse listSubtasks(int parentId) {
        return safe(() -> new ApiResponse(200, bodies(service.listSubtasks(parentId))));
    }

    public ApiResponse breakDownTask(int id, String idempotencyKey) {
        return safe(() -> idempotency.execute(idempotencyKey, new RequestFingerprint("breakdown", id),
                () -> new ApiResponse(201, bodies(service.breakDownTask(id)))));
    }

    public ApiResponse listByPriority(String level) {
        return safe(() -> new ApiResponse(200, bodies(service.listByPriority(level))));
    }

    private static ApiResponse safe(Supplier<ApiResponse> operation) {
        try {
            return operation.get();
        } catch (ApiException e) {
            return ErrorResponseFactory.from(e);
        } catch (Exception e) {
            return ErrorResponseFactory.internal();
        }
    }

    private static List<Map<String, Object>> bodies(List<Task> tasks) {
        return tasks.stream().map(TaskApi::body).toList();
    }

    private static Map<String, Object> body(Task task) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", task.getId());
        result.put("title", task.getTitle());
        result.put("description", task.getDescription());
        result.put("completed", task.isCompleted());
        result.put("dueDate", task.getDueDate());
        result.put("priority", task.getPriority().name());
        result.put("parentId", task.getParentId());
        result.put("createdAt", task.getCreatedAt());
        result.put("recurrence", task.getRecurrence());
        return Collections.unmodifiableMap(result);
    }
}
