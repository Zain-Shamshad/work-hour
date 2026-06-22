package com.workhour.application.usecase;

import com.workhour.application.repository.RecordAttachmentRepository;
import com.workhour.domain.attachment.RecordAttachment;

import java.util.Objects;

public final class SaveAttachmentUseCase {
    private final RecordAttachmentRepository repository;
    public SaveAttachmentUseCase(RecordAttachmentRepository repository) { this.repository = Objects.requireNonNull(repository); }
    public RecordAttachment execute(RecordAttachment attachment) { return repository.save(attachment); }
}
