package model;

import java.util.Locale;

public final class SearchFilter implements TaskFilter {
    private final String search;

    public SearchFilter(String search) { this.search = search.toLowerCase(Locale.ROOT); }

    @Override
    public boolean matches(Task task) {
        return task.getTitle().toLowerCase(Locale.ROOT).contains(search)
                || task.getDescription().toLowerCase(Locale.ROOT).contains(search);
    }
}
