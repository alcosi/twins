package org.twins.face.service.page;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.face.FaceVariantsService;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dao.page.pg002.FacePG002WidgetEntity;
import org.twins.face.dao.page.pg002.FacePG002WidgetRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Page-level widgets of a PG002 page, rendered above the tabs. Widgets rendered inside a tab
 * are served by {@link FacePG002TabWidgetService}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FacePG002WidgetService extends FaceVariantsService<FacePG002WidgetEntity> {
    private final FacePG002WidgetRepository facePG002WidgetRepository;
    private final FaceService faceService;

    @Override
    public CrudRepository<FacePG002WidgetEntity, UUID> entityRepository() {
        return facePG002WidgetRepository;
    }

    @Override
    public Function<FacePG002WidgetEntity, UUID> entityGetIdFunction() {
        return FacePG002WidgetEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FacePG002WidgetEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FacePG002WidgetEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadWidgets(FacePG002Entity src) {
        loadWidgets(Collections.singletonList(src));
    }

    public void loadWidgets(Collection<FacePG002Entity> srcList) {
        loadKit(srcList,
                FacePG002Entity::getId,
                FacePG002Entity::getWidgets,
                FacePG002Entity::setWidgets,
                facePG002WidgetRepository::findByFacePG002IdInAndActiveTrue,
                FacePG002WidgetEntity::getId,
                FacePG002WidgetEntity::getFacePG002Id,
                FacePG002WidgetEntity::setFacePG002);
    }

    @Override
    public List<FacePG002WidgetEntity> getVariants(UUID of) {
        return facePG002WidgetRepository.findByFacePG002IdAndActiveTrue(of);
    }

    public void loadWidgetFaces(FacePG002WidgetEntity src) throws ServiceException {
        loadWidgetFaces(Collections.singletonList(src));
    }

    public void loadWidgetFaces(Collection<FacePG002WidgetEntity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FacePG002WidgetEntity::getWidgetFaceId,
                FacePG002WidgetEntity::getWidgetFace,
                FacePG002WidgetEntity::setWidgetFace);
    }
}
