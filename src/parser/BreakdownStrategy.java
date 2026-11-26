package parser;

import model.Task;
import model.TaskRequest;
import java.util.List;

@FunctionalInterface
public interface BreakdownStrategy {
    List<TaskRequest> breakDown(Task task);
}
