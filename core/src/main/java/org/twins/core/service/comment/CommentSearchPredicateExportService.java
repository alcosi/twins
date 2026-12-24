package org.twins.core.service.comment;

import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class CommentSearchPredicateExportService extends EntityExportService<TwinCommentSearchPredicateEntity> {
    private final CommentSearchPredicateService commentSearchPredicateService;

    public String exportToSql(Collection<UUID> ids) throws ServiceException {
        return exportCollectionToSql(commentSearchPredicateService.findEntitiesSafe(ids).getCollection());
    }

    /** twin_comment_search_predicate has no i18n fields: the export is the entity rows only. */
    @Override
    public String exportCollectionToSql(Collection<TwinCommentSearchPredicateEntity> entities) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        return buildUpsertsSorted(entities, TwinCommentSearchPredicateEntity::getId);
    }
}
