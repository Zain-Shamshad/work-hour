package com.workhour.application.repository;

import com.workhour.domain.attachment.RecordAttachment;

import java.util.List;

public interface RecordAttachmentRepository {
    RecordAttachment save(RecordAttachment attachment);
    List<RecordAttachment> recentForCurrentProfile(int limit);
}
