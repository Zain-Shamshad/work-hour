package com.workhour.domain.importing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImportConflictResolutionStrategyTest {

    @Test
    void defaultDisplayNameIsUserFriendly() {
        assertEquals("Skip existing", ImportConflictResolutionStrategy.SKIP_EXISTING.displayName());
        assertTrue(ImportConflictResolutionStrategy.KEEP_BOTH_AS_VERSION.description().contains("another version"));
    }

    @Test
    void approvalResultIncludesAllProcessedConflictActions() {
        ImportApprovalResult result = new ImportApprovalResult(
                UUID.randomUUID(),
                ImportBatchStatus.PARTIALLY_APPROVED,
                2,
                3,
                4,
                5,
                6,
                7,
                8,
                9,
                ImportConflictResolutionStrategy.MERGE_TAGS
        );

        assertEquals(20, result.processedEntries());
        assertEquals(7, result.heldForUserDecisionEntries());
        assertEquals(ImportConflictResolutionStrategy.MERGE_TAGS, result.conflictStrategy());
    }
}
