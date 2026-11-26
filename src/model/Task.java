package model;

import java.util.Objects;

public final class Task {
    private final int id;
    private final String title;
    private final String description;
    private final boolean completed;
    private final String dueDate;
    private final Priority priority;
    private final Integer parentId;
    private final long createdAt;
    private final String recurrence;

    private Task(Builder builder) {
        id = builder.id;
        title = requireText(builder.title);
        description = requireText(builder.description);
        completed = builder.completed;
        dueDate = builder.dueDate;
        priority = builder.priority;
        parentId = builder.parentId;
        createdAt = builder.createdAt;
        recurrence = builder.recurrence;
    }

    private static String requireText(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Text is required");
        return value;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public boolean isCompleted() { return completed; }
    public String getDueDate() { return dueDate; }
    public Priority getPriority() { return priority; }
    public Integer getParentId() { return parentId; }
    public long getCreatedAt() { return createdAt; }
    public String getRecurrence() { return recurrence; }

    public Builder toBuilder() {
        return new Builder(title, description, completed).id(id).dueDate(dueDate)
                .priority(priority).parentId(parentId).createdAt(createdAt).recurrence(recurrence);
    }

    public static final class Builder {
        private final String title;
        private final String description;
        private final boolean completed;
        private int id;
        private String dueDate;
        private Priority priority = Priority.MEDIUM;
        private Integer parentId;
        private long createdAt = System.currentTimeMillis();
        private String recurrence;

        public Builder(String title, String description, boolean completed) {
            this.title = title;
            this.description = description;
            this.completed = completed;
        }

        public Builder id(int value) { id = value; return this; }
        public Builder dueDate(String value) { dueDate = value; return this; }
        public Builder priority(Priority value) { priority = Objects.requireNonNull(value); return this; }
        public Builder parentId(Integer value) { parentId = value; return this; }
        public Builder createdAt(long value) { createdAt = value; return this; }
        public Builder recurrence(String value) { recurrence = value; return this; }
        public Task build() { return new Task(this); }
    }
}
