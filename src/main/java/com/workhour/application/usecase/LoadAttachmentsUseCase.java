package com.workhour.application.usecase;

import com.workhour.application.repository.RecordAttachmentRepository;
import com.workhour.domain.attachment.RecordAttachment;

import java.util.List;
import java.util.Objects;

public final class LoadAttachmentsUseCase {
    private final RecordAttachmentRepository repository;
    public LoadAttachmentsUseCase(RecordAttachmentRepository repository) { this.repository = Objects.requireNonNull(repository); }
    public List<RecordAttachment> execute(int limit) { return repository.recentForCurrentProfile(limit); }
}
