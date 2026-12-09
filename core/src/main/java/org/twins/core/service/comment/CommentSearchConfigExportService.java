package org.twins.core.service.comment;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateRepository;
import org.twins.core.service.EntityExportService;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Exports configured searches (header + predicate rows) as id-stable SQL INSERTs, suitable for
 * copying a configuration between environments.
 */
@Service
@RequiredArgsConstructor
public class CommentSearchConfigExportService extends EntityExportService<TwinCommentSearchEntity> {
    private final TwinCommentSearchPredicateRepository twinCommentSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<TwinCommentSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, TwinCommentSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(TwinCommentSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                twinCommentSearchPredicateRepository.findByTwinCommentSearchIdIn(searchIds),
                TwinCommentSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
