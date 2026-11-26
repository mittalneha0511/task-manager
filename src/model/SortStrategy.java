package model;

import java.util.Comparator;

@FunctionalInterface
public interface SortStrategy {
    Comparator<Task> comparator(boolean descending);
}
