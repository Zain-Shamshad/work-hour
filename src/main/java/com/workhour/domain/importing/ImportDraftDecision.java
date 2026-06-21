package com.workhour.domain.importing;

public enum ImportDraftDecision {
    SAVED_TO_DRAFT,
    SKIPPED_DUPLICATE,
    BLOCKED_NEEDS_REVIEW,
    FAILED
}
