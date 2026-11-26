package event;

import model.Task;

@FunctionalInterface
public interface TaskEventListener {
    void onEvent(String eventType, Task task);
}
