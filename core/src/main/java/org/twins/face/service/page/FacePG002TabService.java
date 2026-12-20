package org.twins.face.service.page;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dao.page.pg002.FacePG002TabRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FacePG002TabService extends FaceMultiVariantsService<FacePG002TabEntity> {
    private final FacePG002TabRepository facePG002TabRepository;
    private final ResourceService resourceService;
    private final TwinSearchConfigService twinSearchConfigService;

    @Override
    public CrudRepository<FacePG002TabEntity, UUID> entityRepository() {
        return facePG002TabRepository;
    }

    @Override
    public Function<FacePG002TabEntity, UUID> entityGetIdFunction() {
        return FacePG002TabEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FacePG002TabEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FacePG002TabEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        switch (entityValidateMode) {
            case beforeSave:
                if (entity.getCounterTwinSearchId() != null && !SystemIds.TwinSearch.UNLIMITED.equals(entity.getCounterTwinSearchId()))
                    twinSearchConfigService.findEntitySafe(entity.getCounterTwinSearchId());
        }
        return true;
    }

    @Override
    public List<FacePG002TabEntity> getVariants(UUID of) {
        return facePG002TabRepository.findByFacePG002IdAndActiveTrue(of);
    }

    /**
     * Loads only root tabs (parent_face_pg002_tab_id is null) of the given page variant rows
     * (face_pg002.id) - nested tabs ride the {@code children} kit of their parent, mirroring
     * the navbar menu items.
     */
    public void loadTabs(FacePG002Entity src) {
        loadTabs(Collections.singletonList(src));
    }

    public void loadTabs(Collection<FacePG002Entity> srcList) {
        loadKit(srcList,
                FacePG002Entity::getId,
                FacePG002Entity::getTabs,
                FacePG002Entity::setTabs,
                facePG002TabRepository::findByFacePG002IdInAndParentFaceTabIdIsNullAndActiveTrueOrderByOrderAsc,
                FacePG002TabEntity::getId,
                FacePG002TabEntity::getFacePG002Id,
                FacePG002TabEntity::setFacePG002);
    }

    public void loadChildren(FacePG002TabEntity src) {
        loadChildren(Collections.singletonList(src));
    }

    public void loadChildren(Collection<FacePG002TabEntity> srcList) {
        loadKit(srcList,
                FacePG002TabEntity::getId,
                FacePG002TabEntity::getChildren,
                FacePG002TabEntity::setChildren,
                facePG002TabRepository::findByParentFaceTabIdInAndActiveTrueOrderByOrderAsc,
                FacePG002TabEntity::getId,
                FacePG002TabEntity::getParentFaceTabId,
                FacePG002TabEntity::setParentFaceTab);
    }

    public void loadIconResources(FacePG002TabEntity src) throws ServiceException {
        loadIconResources(Collections.singletonList(src));
    }

    public void loadIconResources(Collection<FacePG002TabEntity> srcCollection) throws ServiceException {
        resourceService.load(srcCollection,
                FacePG002TabEntity::getIconResourceId,
                FacePG002TabEntity::getIconResource,
                FacePG002TabEntity::setIconResource);
    }
}
