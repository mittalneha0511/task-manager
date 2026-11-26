package model;

public record PriorityFilter(Priority priority) implements TaskFilter {
    @Override public boolean matches(Task task) { return task.getPriority() == priority; }
}
