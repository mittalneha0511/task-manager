package model;

public record TaskRequest(String title, String description, String completed,
                          String dueDate, String priority) {}
