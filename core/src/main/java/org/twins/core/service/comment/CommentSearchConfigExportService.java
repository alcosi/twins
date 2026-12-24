package org.twins.core.service.comment;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.service.EntityExportService;

@Service
@RequiredArgsConstructor
public class CommentSearchConfigExportService extends EntityExportService<TwinCommentSearchEntity> {
    private final CommentSearchConfigService commentSearchConfigService;
    private final CommentSearchPredicateExportService commentSearchPredicateExportService;

    public String exportToSql(Collection<UUID> ids, boolean includePredicates) throws ServiceException {
        return exportCollectionToSql(commentSearchConfigService.findEntitiesSafe(ids).getCollection(), includePredicates);
    }

    @Override
    public String exportCollectionToSql(Collection<TwinCommentSearchEntity> entities) throws ServiceException {
        return exportCollectionToSql(entities, true);
    }

    /** FK-safe order: search header → predicates. No i18n fields in these tables. */
    public String exportCollectionToSql(Collection<TwinCommentSearchEntity> entities, boolean includePredicates) throws ServiceException {
        if (CollectionUtils.isEmpty(entities))
            return "";
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildUpsertsSorted(entities, TwinCommentSearchEntity::getId));
        if (includePredicates) {
            commentSearchConfigService.loadPredicateKit(entities);
            List<TwinCommentSearchPredicateEntity> children = new ArrayList<>();
            for (TwinCommentSearchEntity entity : entities) {
                if (entity.getPredicateKit() != null)
                    children.addAll(entity.getPredicateKit().getCollection());
            }
            sqlParts.addNotBlank(commentSearchPredicateExportService.exportCollectionToSql(children));
        }
        return String.join("\n", sqlParts);
    }
}
