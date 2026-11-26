package parser;

import model.Task;
import model.TaskRequest;
import java.util.Arrays;
import java.util.List;

public final class RuleBasedBreakdownStrategy implements BreakdownStrategy {
    @Override
    public List<TaskRequest> breakDown(Task task) {
        return Arrays.stream(task.getDescription().split("(?i)\\s+and\\s+|,"))
                .map(String::strip)
                .filter(part -> !part.isEmpty())
                .map(part -> new TaskRequest(part, part, "false", null, null))
                .toList();
    }
}
