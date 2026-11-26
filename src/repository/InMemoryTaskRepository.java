package repository;

import model.Task;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class InMemoryTaskRepository implements TaskRepository {
    private static final InMemoryTaskRepository INSTANCE = new InMemoryTaskRepository();
    private final Map<Integer, Task> tasks = new LinkedHashMap<>();
    private int nextId = 1;

    private InMemoryTaskRepository() {}

    public static InMemoryTaskRepository getInstance() { return INSTANCE; }

    @Override
    public synchronized Task save(Task task) {
        Task saved = task.getId() == 0 ? task.toBuilder().id(nextId++).build() : task;
        tasks.put(saved.getId(), saved);
        return saved;
    }

    @Override
    public synchronized Optional<Task> findById(int id) {
        return Optional.ofNullable(tasks.get(id));
    }

    @Override
    public synchronized List<Task> findAll() {
        return List.copyOf(tasks.values());
    }

    @Override
    public synchronized void delete(int id) {
        tasks.remove(id);
    }
}
