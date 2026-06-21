package com.workhour.domain.importing;

import java.util.Objects;

/**
 * Defines what approval should do when a draft import entry has the same work date
 * as an existing final work entry.
 */
public enum ImportConflictResolutionStrategy {
    SKIP_EXISTING("Skip existing", "Leave existing final entries unchanged and mark conflicting draft entries as skipped."),
    REPLACE_EXISTING("Replace existing", "Overwrite the existing final entry for the date with the imported entry."),
    MERGE_TAGS("Merge tags", "Keep the existing final entry duration/pay data and merge the imported tags/notes into it."),
    KEEP_BOTH_AS_VERSION("Keep both as version", "Insert the imported entry as another version for the same date."),
    ASK_USER("Ask user later", "Do not approve conflicting entries yet. Keep them draft-ready for a later per-entry decision.");

    private final String displayName;
    private final String description;

    ImportConflictResolutionStrategy(String displayName, String description) {
        this.displayName = Objects.requireNonNull(displayName, "displayName cannot be null");
        this.description = Objects.requireNonNull(description, "description cannot be null");
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
