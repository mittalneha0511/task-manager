package model;

import java.util.Comparator;

public final class SortByCreatedAt implements SortStrategy {
    @Override
    public Comparator<Task> comparator(boolean descending) {
        Comparator<Task> comparator = Comparator.comparingLong(Task::getCreatedAt);
        return descending ? comparator.reversed() : comparator;
    }
}
