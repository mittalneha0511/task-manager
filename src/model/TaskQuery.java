package model;

import java.util.ArrayList;
import java.util.List;

public final class TaskQuery {
    private final List<TaskFilter> filters;
    private final SortStrategy sort;
    private final String order;
    private final int page;
    private final int pageSize;

    private TaskQuery(Builder builder) {
        filters = List.copyOf(builder.filters);
        sort = builder.sort;
        order = builder.order;
        page = builder.page;
        pageSize = builder.pageSize;
    }

    public List<TaskFilter> filters() { return filters; }
    public SortStrategy sort() { return sort; }
    public String order() { return order; }
    public int page() { return page; }
    public int pageSize() { return pageSize; }

    public static final class Builder {
        private final List<TaskFilter> filters = new ArrayList<>();
        private SortStrategy sort = new SortByCreatedAt();
        private String order = "asc";
        private int page = 1;
        private int pageSize = 10;

        public Builder filter(TaskFilter value) { filters.add(value); return this; }
        public Builder sortBy(SortStrategy value) { sort = value; return this; }
        public Builder order(String value) { order = value; return this; }
        public Builder page(int value) { page = value; return this; }
        public Builder pageSize(int value) { pageSize = value; return this; }
        public TaskQuery build() { return new TaskQuery(this); }
    }
}
