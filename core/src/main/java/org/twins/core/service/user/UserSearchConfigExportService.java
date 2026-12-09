package org.twins.core.service.user;

import lombok.RequiredArgsConstructor;
import org.cambium.common.StringList;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Service;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dao.user.UserSearchPredicateRepository;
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
public class UserSearchConfigExportService extends EntityExportService<UserSearchEntity> {
    private final UserSearchPredicateRepository userSearchPredicateRepository;

    @Override
    public String exportCollectionToSql(Collection<UserSearchEntity> searches) throws ServiceException {
        if (CollectionUtils.isEmpty(searches)) {
            return "";
        }
        var sqlParts = new StringList();
        sqlParts.addNotBlank(buildInsertsSorted(searches, UserSearchEntity::getId));
        List<UUID> searchIds = searches.stream().map(UserSearchEntity::getId).toList();
        sqlParts.addNotBlank(buildInsertsSorted(
                userSearchPredicateRepository.findByUserSearchIdIn(searchIds),
                UserSearchPredicateEntity::getId));
        return String.join("\n", sqlParts);
    }
}
