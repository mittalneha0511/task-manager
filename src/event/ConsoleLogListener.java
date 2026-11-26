package event;

import model.Task;

public final class ConsoleLogListener implements TaskEventListener {
    @Override
    public void onEvent(String eventType, Task task) {
        System.out.printf("Event %s for task %d%n", eventType, task.getId());
    }
}
