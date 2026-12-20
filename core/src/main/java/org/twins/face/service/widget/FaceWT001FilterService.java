package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.KitUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterEntity;
import org.twins.face.dao.widget.wt001.FaceWT001FilterRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001FilterService extends FaceMultiVariantsService<FaceWT001FilterEntity> {
    private final FaceWT001FilterRepository faceWT001FilterRepository;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001FilterEntity, UUID> entityRepository() {
        return faceWT001FilterRepository;
    }

    @Override
    public Function<FaceWT001FilterEntity, UUID> entityGetIdFunction() {
        return FaceWT001FilterEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001FilterEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001FilterEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getParentFaceFilterId() == null) {
                    // this root filter may already be a parent: switching its twinClassField away
                    // from a link type would silently break the nested filter that narrows its
                    // dropdown (the child's field lives on the class that link points to)
                    if (faceWT001FilterRepository.existsByParentFaceFilterId(entity.getId())) {
                        loadTwinClassFields(entity);
                        if (twinClassFieldService.getConfiguredLink(entity.getTwinClassField()) == null)
                            return logErrorAndReturnFalse(entity.logNormal() + " has a nested filter, so its twinClassField[" + entity.getTwinClassFieldId() + "] must point to a twin via a link");
                    }
                    return true;
                }
                // all checks go through load* methods: preloaded transients (parentFaceFilter,
                // twinClassField, chainFilter) are reused instead of re-fetched; a dangling
                // parentFaceFilterId fails inside the secure load (ifMissedThrows)
                loadParentFaceFilter(entity);
                FaceWT001FilterEntity parentFilter = entity.getParentFaceFilter();
                if (entity.getFaceWT001Id() == null || !entity.getFaceWT001Id().equals(parentFilter.getFaceWT001Id()))
                    return logErrorAndReturnFalse(entity.logNormal() + " parent " + parentFilter.logNormal() + " belongs to another widget variant faceWT001[" + parentFilter.getFaceWT001Id() + "]");
                // cascading only makes sense when the parent filter's field points to a twin via a link:
                // the nested filter narrows the dropdown of the twins offered by that link
                loadTwinClassFields(parentFilter);
                if (twinClassFieldService.getConfiguredLink(parentFilter.getTwinClassField()) == null)
                    return logErrorAndReturnFalse(entity.logNormal() + " parent " + parentFilter.logNormal() + " twinClassField[" + parentFilter.getTwinClassFieldId() + "] does not point to a twin via a link - nesting is not correct for it");
        }
        return true;
    }

    @Override
    public List<FaceWT001FilterEntity> getVariants(UUID faceWT001Id) {
        return faceWT001FilterRepository.findByFaceWT001IdAndActiveTrue(faceWT001Id);
    }

    /**
     * Loads ALL filter rows of the given widget variant rows (face_wt001.id) into the
     * {@code filters} kit (base loadKit: one bulk query, grouping, back-pointers) and builds
     * the {@code rootFilters} rendering view ({@link #collectRootFilters}). Transient batch
     * loading (twinClassFields, validator rules) stays with the mapper: it collects the full
     * set through the {@code faceWT001} back-pointer ({@link KitUtils#collectKitItems}) -
     * nested filters are converted through single convert() recursion and bypass
     * collection-level batches.
     */
    public void loadFilters(FaceWT001Entity src) {
        loadFilters(Collections.singletonList(src));
    }

    public void loadFilters(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getFilters,
                FaceWT001Entity::setFilters,
                faceWT001FilterRepository::findByFaceWT001IdInAndActiveTrue,
                FaceWT001FilterEntity::getId,
                FaceWT001FilterEntity::getFaceWT001Id,
                FaceWT001FilterEntity::setFaceWT001);
        collectRootFilters(srcList);
    }

    /**
     * Links the cascade chains in memory (onto the {@code chainFilter} transient of each
     * filter) and puts the chain roots into the {@code rootFilters} kit - the rendering view;
     * nested filters ride the {@code chainFilter} of their parent. A nested filter always
     * belongs to the same widget variant row (composite FK), so chains never cross widgets and
     * are linked per widget ({@link KitUtils#toChainRootsKit}) - no per-level loading.
     * Idempotent: widgets with an already built view or a not-yet-loaded kit are skipped.
     */
    public void collectRootFilters(Collection<FaceWT001Entity> srcList) {
        for (FaceWT001Entity widget : srcList) {
            if (widget.getRootFilters() != null || widget.getFilters() == null)
                continue;
            // runs on the FULL kit (roots + nested), so every row gets its chainFilter linked
            // exactly once
            widget.setRootFilters(KitUtils.toChainRootsKit(widget.getFilters(),
                    FaceWT001FilterEntity::getId,
                    FaceWT001FilterEntity::getParentFaceFilterId,
                    FaceWT001FilterEntity::setChainFilter,
                    FaceWT001FilterEntity::setParentFaceFilter));
        }
    }

    public void loadTwinClassFields(FaceWT001FilterEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001FilterEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001FilterEntity::getTwinClassFieldId,
                FaceWT001FilterEntity::getTwinClassField,
                FaceWT001FilterEntity::setTwinClassField);
    }

    public void loadParentFaceFilter(FaceWT001FilterEntity src) throws ServiceException {
        loadParentFaceFilters(Collections.singletonList(src));
    }

    public void loadParentFaceFilters(Collection<FaceWT001FilterEntity> srcCollection) throws ServiceException {
        load(srcCollection,
                FaceWT001FilterEntity::getParentFaceFilterId,
                FaceWT001FilterEntity::getParentFaceFilter,
                FaceWT001FilterEntity::setParentFaceFilter);
    }
}
