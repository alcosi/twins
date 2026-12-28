package org.twins.core.service.twinclassfield;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleEntity;
import org.twins.core.dao.validator.TwinClassFieldActionValidatorRuleRepository;
import org.twins.core.service.twinclass.TwinClassService;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinClassFieldActionValidatorRuleService extends EntitySecureFindServiceImpl<TwinClassFieldActionValidatorRuleEntity> {
    private final TwinClassFieldActionValidatorRuleRepository repository;
    @Lazy
    private final TwinClassService twinClassService;

    @Override
    public CrudRepository<TwinClassFieldActionValidatorRuleEntity, UUID> entityRepository() {
        return repository;
    }

    @Override
    public Function<TwinClassFieldActionValidatorRuleEntity, UUID> entityGetIdFunction() {
        return TwinClassFieldActionValidatorRuleEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinClassFieldActionValidatorRuleEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) {
        return false;
    }

    @Override
    public boolean validateEntity(TwinClassFieldActionValidatorRuleEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) {
        return true;
    }

    public List<TwinClassFieldActionValidatorRuleEntity> findByTwinClassFieldIdInOrderByOrder(Set<UUID> twinClassFieldIds) {
        return repository.findByTwinClassFieldIdInOrderByOrder(twinClassFieldIds);
    }

    /**
     * TWINS-992: class-scoped rules — all rules configured on the given classes (extends chains,
     * GLOBAL_ANCESTOR included), ordered by the rule "order" within each (class, field, action) triple.
     */
    public List<TwinClassFieldActionValidatorRuleEntity> findByTwinClassIdInOrderByOrder(Collection<UUID> twinClassIds) {
        return repository.findByTwinClassIdInOrderByOrder(twinClassIds);
    }

    public void loadTwinClass(TwinClassFieldActionValidatorRuleEntity src) throws ServiceException {
        loadTwinClass(Collections.singletonList(src));
    }

    public void loadTwinClass(Collection<TwinClassFieldActionValidatorRuleEntity> srcCollection) throws ServiceException {
        twinClassService.load(
                srcCollection,
                TwinClassFieldActionValidatorRuleEntity::getTwinClassId,
                TwinClassFieldActionValidatorRuleEntity::getTwinClass,
                TwinClassFieldActionValidatorRuleEntity::setTwinClass
        );
    }
}
