package model;

import java.util.Comparator;

public final class SortByDueDate implements SortStrategy {
    @Override
    public Comparator<Task> comparator(boolean descending) {
        Comparator<String> dates = descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
        return Comparator.comparing(Task::getDueDate, Comparator.nullsLast(dates));
    }
}
