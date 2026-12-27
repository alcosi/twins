package org.twins.core.service.datalist;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ErrorCode;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.domain.EntityDuplicateCollector;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigDuplicate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.EntityDuplicateService;
import org.twins.core.service.auth.AuthService;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataListOptionSearchConfigDuplicateService extends EntityDuplicateService<DataListOptionSearchConfigDuplicate, DataListOptionSearchEntity, Void> {
    @Lazy
    private final DataListOptionSearchConfigService dataListOptionSearchConfigService;
    @Lazy
    private final DataListOptionSearchPredicateDuplicateService dataListOptionSearchPredicateDuplicateService;
    private final AuthService authService;

    @Override
    protected EntitySecureFindServiceImpl<DataListOptionSearchEntity> entityService() {
        return dataListOptionSearchConfigService;
    }

    @Override
    protected Class<DataListOptionSearchEntity> getEntityClass() {
        return DataListOptionSearchEntity.class;
    }

    @Override
    protected DataListOptionSearchConfigDuplicate createNewDuplicate() {
        return new DataListOptionSearchConfigDuplicate();
    }

    @Override
    protected ErrorCode getKeyDuplicatedErrorCode() {
        return ErrorCodeTwins.ENTITY_ALREADY_EXIST;
    }

    @Override
    protected void validateKeyUniqueness(Collection<DataListOptionSearchConfigDuplicate> duplicates) throws ServiceException {
        // the base collector keeps one copy per (original, target parent): a repeated pair would be dropped silently
        Set<String> requested = new HashSet<>();
        for (DataListOptionSearchConfigDuplicate duplicate : duplicates) {
            if (!requested.add(duplicate.getOriginalEntityId() + ":" + duplicate.getNewParentEntityId()))
                throw new ServiceException(ErrorCodeTwins.ENTITY_ALREADY_EXIST, "data list option search config[" + duplicate.getOriginalEntityId() + "] is requested more than once, send one duplicate request per copy");
        }
    }

    @Override
    protected EntitySecureFindServiceImpl<Void> entityParentService() {
        return null; // top-level entity
    }

    @Override
    protected void loadFor(Collection<Void> parents) {
        // top-level entity — no parent, nothing to load
    }

    @Override
    protected Kit<DataListOptionSearchEntity, UUID> extractorChildren(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected UUID extractParentId(Void parent) {
        return null; // top-level entity — never invoked
    }

    @Override
    protected void setNewParentEntity(DataListOptionSearchEntity newEntity, Void parentEntity) {
        // no parent
    }

    @Override
    protected List<ChildCascade<DataListOptionSearchConfigDuplicate, DataListOptionSearchEntity>> childCascades() {
        return List.of(
                new ChildCascade<>(DataListOptionSearchConfigDuplicate::isDuplicatePredicates, dataListOptionSearchPredicateDuplicateService)
        );
    }

    @Override
    protected DataListOptionSearchEntity createNewEntity(DataListOptionSearchConfigDuplicate duplicate, EntityDuplicateCollector duplicateCollector) throws ServiceException {
        DataListOptionSearchEntity original = duplicate.getOriginalEntity();
        // the copy always lands in the current domain, also when the original is a system (domain-less) row
        return new DataListOptionSearchEntity()
                .setId(UuidUtils.generate())
                .setDomainId(authService.getApiUser().getDomainId())
                .setName(StringUtils.isNotBlank(duplicate.getNewName()) ? duplicate.getNewName() : original.getName())
                .setForceSorting(original.getForceSorting())
                .setOptionSorterFeaturerId(original.getOptionSorterFeaturerId())
                .setOptionSorterParams(original.getOptionSorterParams() != null ? new HashMap<>(original.getOptionSorterParams()) : null);
    }
}
