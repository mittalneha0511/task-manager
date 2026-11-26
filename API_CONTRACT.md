# Task API contract

Call methods on a `TaskApi` instance. Each returns `ApiResponse(int statusCode, Object body)`. Use `toJson()` to serialize the body, or print the response to display the status followed by JSON.

## Types

**Task request**

| Field | Java input | Rules |
| --- | --- | --- |
| `title` | String | Required, nonblank |
| `description` | String | Required, nonblank |
| `completed` | String | Required, exactly `"true"` or `"false"` |
| `dueDate` | String | Null or a real date in `YYYY-MM-DD` format |
| `priority` | String | `LOW`, `MEDIUM`, `HIGH`, or null for `MEDIUM` |

**Task response**

`id` is an integer assigned by the repository, starting at 1. `title` and `description` are strings. `completed` is a boolean. `dueDate` is a date string or null. `priority` is a string. `parentId` is an integer for a subtask and null for a top-level task. `createdAt` is epoch milliseconds. `recurrence` is a string or null. Created-from-text tasks and generated subtasks start open.

## Operations

| Java method | Success and behavior | Errors apart from 500 |
| --- | --- | --- |
| `createTask(request, key)` | 201 with the new top-level task. | 400 invalid request, 422 key conflict |
| `getTask(id)` | 200 with the matching task. | 404 unknown ID |
| `listTasks(query)` | 200 with `tasks`, `page`, `pageSize`, and `total` (before pagination). | 400 invalid pagination or sort options |
| `updateTask(id, request)` | 200 with the replaced editable fields. Creation time, parent, and recurrence carry forward. The request is a full replacement of editable fields. | 400 invalid request, 404 unknown ID |
| `deleteTask(id)` | 200 with the removed task. A top-level task and all its children are removed together. | 404 unknown ID |
| `createTaskFromText(text, key)` | 201 with one new task parsed against the current date. | 400 blank text, 422 key conflict, 502 provider failure or invalid output, 503 missing key in live mode |
| `createSubtask(parentId, request)` | 201 with the new child task. | 400 invalid request or nested child, 404 unknown parent |
| `listSubtasks(parentId)` | 200 with direct children in repository order. An existing task with no children returns an empty array. | 404 unknown ID |
| `breakDownTask(id, key)` | 201 with the new children. All suggestions are validated before writing. Invalid output or a failed provider call saves zero tasks. | 400 task is already a subtask, 404 unknown ID, 422 key conflict, 502 provider failure or invalid output, 503 missing key in live mode |
| `listByPriority(level)` | 200 with all tasks at that priority in repository order. | 400 level is outside `LOW`, `MEDIUM`, `HIGH` |

Queries include top-level tasks and subtasks. Filters combine with AND. The search filter matches a case-insensitive substring in the title or description. Defaults are created-at ascending, page 1, size 10. Pass `SortByDueDate` to sort by date with undated tasks last in both directions. Ties use ID ascending. A valid page past the end contains an empty `tasks` array. A null query uses all defaults.

## Retries

Pass null for a call without idempotency. A non-null key is shared across the three key-aware operations in the process. The request fingerprint includes the operation and exact inputs (or the parent ID for breakdown). A repeated key and fingerprint replays the original status and body, even if the task has since changed or been deleted. A different operation or fingerprint with the same key yields 422. Failed calls leave the key available. Tasks and keys expire when the program exits.

## Errors

Every operation can return 500 for an unexpected exception. Error bodies always use this structure:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "details": [{ "field": "title", "issue": "must not be empty" }]
  }
}
```

`code` and `message` are strings. `details` is an array of objects with string `field` and `issue` values for validation errors, and an empty array for the other errors.

| Status | Code | When returned |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Caller input fails validation. |
| 404 | `NOT_FOUND` | Requested task or parent is missing. |
| 422 | `IDEMPOTENCY_CONFLICT` | A key was used for a different successful request. |
| 500 | `INTERNAL_ERROR` | An unexpected exception reached the API boundary. |
| 502 | `BAD_GATEWAY` | Provider call failed, timed out, or produced invalid results. |
| 503 | `SERVICE_UNAVAILABLE` | Live provider mode has no configured API key. |
