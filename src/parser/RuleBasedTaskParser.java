package parser;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Locale;

public final class RuleBasedTaskParser implements TaskParser {
    @Override
    public ParsedTask parse(String text, String today) {
        String title = text.strip();
        String lower = title.toLowerCase(Locale.ROOT);
        if (lower.startsWith("remind me to ")) title = title.substring("remind me to ".length());
        LocalDate date = LocalDate.parse(today);
        String dueDate = null;
        String recurrence = null;
        var words = Arrays.asList(lower.split("[^a-z0-9]+"));
        if (words.contains("tomorrow")) dueDate = date.plusDays(1).toString();
        if (lower.contains("every month")) recurrence = "MONTHLY";
        if (recurrence != null && words.contains("1st")) {
            recurrence = "MONTHLY ON DAY 1";
            if (date.getDayOfMonth() != 1) date = date.plusMonths(1).withDayOfMonth(1);
            dueDate = date.toString();
        }
        return new ParsedTask(title, text.strip(), dueDate, recurrence);
    }
}
