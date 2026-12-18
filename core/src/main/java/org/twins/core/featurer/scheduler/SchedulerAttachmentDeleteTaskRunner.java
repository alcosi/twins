package org.twins.core.featurer.scheduler;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.twins.core.dao.attachment.AttachmentDeleteTaskEntity;
import org.twins.core.dao.attachment.AttachmentDeleteTaskRepository;
import org.twins.core.enums.attachment.AttachmentDeleteTaskStatus;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.scheduler.tasks.AttachmentDeleteTask;
import org.twins.core.service.attachment.AttachmentDeleteTaskService;

import java.util.Collection;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.stream.StreamSupport;

@Slf4j
@Service
@Featurer(
        id = FeaturerTwins.ID_5001,
        name = "SchedulerAttachmentDeleteTaskRunner",
        description = "Scheduler for clearing external file storages after twin/attachment deletion"
)
public class SchedulerAttachmentDeleteTaskRunner extends SchedulerTaskRunner<AttachmentDeleteTask, AttachmentDeleteTaskEntity> {

    private final AttachmentDeleteTaskRepository attachmentDeleteTaskRepository;
    private final AttachmentDeleteTaskService attachmentDeleteTaskService;

    protected SchedulerAttachmentDeleteTaskRunner(@Qualifier("attachmentDeleteTaskExecutor") Executor taskExecutor,
                                                  AttachmentDeleteTaskRepository attachmentDeleteTaskRepository,
                                                  AttachmentDeleteTaskService attachmentDeleteTaskService) {
        super(taskExecutor);
        this.attachmentDeleteTaskRepository = attachmentDeleteTaskRepository;
        this.attachmentDeleteTaskService = attachmentDeleteTaskService;
    }

    @Override
    protected Class<AttachmentDeleteTask> getTaskClass() {
        return AttachmentDeleteTask.class;
    }

    @Override
    protected Collection<AttachmentDeleteTaskEntity> setStatusAndSave(Collection<AttachmentDeleteTaskEntity> collectedEntities) {
        collectedEntities.forEach(task -> task.setStatus(AttachmentDeleteTaskStatus.IN_PROGRESS));
        return StreamSupport.stream(attachmentDeleteTaskRepository.saveAll(collectedEntities).spliterator(), false).toList();
    }

    @Override
    protected void revertStatusAndSave(Collection<AttachmentDeleteTaskEntity> entities) {
        entities.forEach(entity -> entity.setStatus(AttachmentDeleteTaskStatus.NEED_START));
        attachmentDeleteTaskRepository.saveAll(entities);
    }

    @Override
    protected List<AttachmentDeleteTaskEntity> collectAll() {
        return attachmentDeleteTaskRepository.findByStatusIn(List.of(AttachmentDeleteTaskStatus.NEED_START));
    }

    @Override
    protected List<AttachmentDeleteTaskEntity> collectBatch(int batchSize) {
        return attachmentDeleteTaskRepository.findByStatusIn(List.of(AttachmentDeleteTaskStatus.NEED_START), PageRequest.of(0, batchSize));
    }

    @Override
    protected void afterCollect(Collection<AttachmentDeleteTaskEntity> collectedEntities)  {
        try {
            // scheduler thread inside the claim transaction: no ApiUser / request context here — the secure
            // storage load would fail on the request-scoped ApiUser proxy, so only the unsafe batch load is allowed.
            // ServiceException = business problem (e.g. a dangling storage reference) → per-task fallback;
            // anything else propagates and rolls the claim back (the batch is retried on the next tick).
            attachmentDeleteTaskService.loadStorageUnsafe(collectedEntities);
        } catch (ServiceException e) {
            log.error("Batch storage load failed for {} attachment delete task(s), falling back to per-task load: {}", collectedEntities.size(), e.log());
        }
    }
}
