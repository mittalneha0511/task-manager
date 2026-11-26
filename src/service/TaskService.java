package service;

import event.TaskEventListener;
import exception.ApiException.Issue;
import exception.BadGatewayException;
import exception.NotFoundException;
import exception.ValidationException;
import model.Priority;
import model.PriorityFilter;
import model.Task;
import model.TaskQuery;
import model.TaskRequest;
import parser.BreakdownStrategy;
import parser.TaskParser;
import repository.TaskRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class TaskService {
    public record Page(List<Task> tasks, int page, int pageSize, int total) {}

    private static final Logger LOG = Logger.getLogger(TaskService.class.getName());
    private static final TaskQuery DEFAULT_QUERY = new TaskQuery.Builder().build();
    private final TaskRepository repository;
    private final TaskParser parser;
    private final BreakdownStrategy breakdown;
    private final Clock clock;
    private final List<TaskEventListener> listeners = new CopyOnWriteArrayList<>();

    public TaskService(TaskRepository repository, TaskParser parser, BreakdownStrategy breakdown, Clock clock) {
        this.repository = repository;
        this.parser = parser;
        this.breakdown = breakdown;
        this.clock = clock;
    }

    public void addListener(TaskEventListener listener) { listeners.add(listener); }
    public void removeListener(TaskEventListener listener) { listeners.remove(listener); }

    private void notifyListeners(String event, Task task) {
        for (TaskEventListener listener : listeners) {
            try {
                listener.onEvent(event, task);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Task event listener failed");
            }
        }
    }

    private static Priority priority(String value) {
        try {
            return Priority.valueOf(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new ValidationException("priority", "must be LOW, MEDIUM, or HIGH");
        }
    }

    private Task.Builder validated(TaskRequest request) {
        if (request == null) throw new ValidationException("request", "must be provided");
        List<Issue> issues = new ArrayList<>();
        if (blank(request.title())) issues.add(new Issue("title", "must not be empty"));
        if (blank(request.description())) issues.add(new Issue("description", "must not be empty"));
        if (!"true".equals(request.completed()) && !"false".equals(request.completed())) {
            issues.add(new Issue("completed", "must be exactly true or false"));
        }
        String date = request.dueDate();
        if (date != null && !validDate(date)) issues.add(new Issue("dueDate", "must be a real YYYY-MM-DD date"));
        Priority level = Priority.MEDIUM;
        if (request.priority() != null) {
            try {
                level = priority(request.priority());
            } catch (ValidationException e) {
                issues.addAll(e.details());
            }
        }
        if (!issues.isEmpty()) throw new ValidationException(issues);
        return new Task.Builder(request.title(), request.description(), Boolean.parseBoolean(request.completed()))
                .dueDate(date).priority(level).createdAt(clock.millis());
    }

    private static boolean validDate(String value) {
        if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || value.startsWith("0000")) return false;
        try {
            LocalDate.parse(value);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }

    public Task createTask(TaskRequest request) {
        return saveNew(validated(request).build());
    }

    private Task saveNew(Task task) {
        Task saved = repository.save(task);
        notifyListeners("created", saved);
        return saved;
    }

    public Task createTaskFromText(String text) {
        if (blank(text)) throw new ValidationException("text", "must not be empty");
        Task task;
        try {
            var parsed = parser.parse(text, LocalDate.now(clock).toString());
            if (parsed == null || (parsed.recurrence() != null && parsed.recurrence().isBlank())) {
                throw new BadGatewayException("Parser returned invalid task data");
            }
            task = validated(new TaskRequest(parsed.title(), parsed.description(), "false",
                    parsed.dueDate(), null)).recurrence(parsed.recurrence()).build();
        } catch (ValidationException e) {
            throw new BadGatewayException("Parser returned invalid task data");
        }
        return saveNew(task);
    }

    public Task getTask(int id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Task " + id + " was not found"));
    }

    public Task updateTask(int id, TaskRequest request) {
        Task old;
        Task updated;
        synchronized (repository) {
            old = getTask(id);
            updated = repository.save(validated(request).id(id).createdAt(old.getCreatedAt())
                    .recurrence(old.getRecurrence()).parentId(old.getParentId()).build());
        }
        notifyListeners("updated", updated);
        if (!old.isCompleted() && updated.isCompleted()) notifyListeners("completed", updated);
        return updated;
    }

    public Task deleteTask(int id) {
        Task task;
        List<Task> children;
        synchronized (repository) {
            task = getTask(id);
            children = childrenOf(id);
            children.forEach(child -> repository.delete(child.getId()));
            repository.delete(id);
        }
        children.forEach(child -> notifyListeners("deleted", child));
        notifyListeners("deleted", task);
        return task;
    }

    private Task parentTask(int id) {
        Task task = getTask(id);
        if (task.getParentId() != null) throw new ValidationException("parentId", "must identify a top-level task");
        return task;
    }

    public Task createSubtask(int parentId, TaskRequest request) {
        Task saved;
        synchronized (repository) {
            parentTask(parentId);
            saved = repository.save(validated(request).parentId(parentId).build());
        }
        notifyListeners("created", saved);
        return saved;
    }

    public List<Task> listSubtasks(int parentId) {
        synchronized (repository) {
            getTask(parentId);
            return childrenOf(parentId);
        }
    }

    private List<Task> childrenOf(int parentId) {
        return repository.findAll().stream()
                .filter(task -> Integer.valueOf(parentId).equals(task.getParentId())).toList();
    }

    public List<Task> breakDownTask(int id) {
        Task parent = parentTask(id);
        List<Task> candidates;
        try {
            List<TaskRequest> suggestions = breakdown.breakDown(parent);
            if (suggestions == null || suggestions.isEmpty()) {
                throw new BadGatewayException("Breakdown returned no subtasks");
            }
            candidates = suggestions.stream().map(request -> validated(request).parentId(id).build()).toList();
        } catch (ValidationException e) {
            throw new BadGatewayException("Breakdown returned invalid subtasks");
        }
        List<Task> saved;
        synchronized (repository) {
            parentTask(id);
            saved = candidates.stream().map(repository::save).toList();
        }
        saved.forEach(task -> notifyListeners("created", task));
        return saved;
    }

    public Page listTasks(TaskQuery query) {
        TaskQuery effective = query == null ? DEFAULT_QUERY : query;
        List<Issue> issues = new ArrayList<>();
        if (effective.page() < 1) issues.add(new Issue("page", "must be at least 1"));
        if (effective.pageSize() < 1) issues.add(new Issue("pageSize", "must be at least 1"));
        boolean descending = "desc".equals(effective.order());
        if (!descending && !"asc".equals(effective.order())) issues.add(new Issue("order", "must be asc or desc"));
        if (effective.sort() == null) issues.add(new Issue("sortBy", "must provide a sort strategy"));
        if (!issues.isEmpty()) throw new ValidationException(issues);

        List<Task> matches = repository.findAll().stream()
                .filter(task -> effective.filters().stream().allMatch(filter -> filter.matches(task)))
                .sorted(effective.sort().comparator(descending).thenComparingInt(Task::getId)).toList();
        long offset = (long) (effective.page() - 1) * effective.pageSize();
        int from = (int) Math.min(offset, matches.size());
        int to = (int) Math.min(offset + effective.pageSize(), matches.size());
        return new Page(matches.subList(from, to), effective.page(), effective.pageSize(), matches.size());
    }

    public List<Task> listByPriority(String level) {
        PriorityFilter filter = new PriorityFilter(priority(level));
        return repository.findAll().stream().filter(filter::matches).toList();
    }
}
