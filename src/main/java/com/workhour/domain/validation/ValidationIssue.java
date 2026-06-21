package com.workhour.domain.validation;

public record ValidationIssue(
        IssueSeverity severity,
        String code,
        String field,
        String message
) {
    public static ValidationIssue error(String code, String field, String message) {
        return new ValidationIssue(IssueSeverity.ERROR, code, field, message);
    }

    public static ValidationIssue warning(String code, String field, String message) {
        return new ValidationIssue(IssueSeverity.WARNING, code, field, message);
    }

    public static ValidationIssue info(String code, String field, String message) {
        return new ValidationIssue(IssueSeverity.INFO, code, field, message);
    }
}
