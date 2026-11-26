package event;

import model.Task;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AuditTrailListener implements TaskEventListener {
    private final Map<String, Integer> counts = new ConcurrentHashMap<>();

    @Override
    public void onEvent(String eventType, Task task) {
        counts.merge(eventType, 1, Integer::sum);
    }

    public int count(String eventType) { return counts.getOrDefault(eventType, 0); }
}
