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
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dao.page.pg002.FacePG002TabWidgetEntity;
import org.twins.face.dao.page.pg002.FacePG002TabWidgetRepository;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Widgets rendered inside a PG002 tab. Page-level widgets rendered above the tabs
 * are served by {@link FacePG002WidgetService}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FacePG002TabWidgetService extends FaceVariantsService<FacePG002TabWidgetEntity> {
    private final FacePG002TabWidgetRepository facePG002TabWidgetRepository;
    private final FaceService faceService;

    @Override
    public CrudRepository<FacePG002TabWidgetEntity, UUID> entityRepository() {
        return facePG002TabWidgetRepository;
    }

    @Override
    public Function<FacePG002TabWidgetEntity, UUID> entityGetIdFunction() {
        return FacePG002TabWidgetEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FacePG002TabWidgetEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FacePG002TabWidgetEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public void loadWidgets(FacePG002TabEntity src) {
        loadWidgets(Collections.singletonList(src));
    }

    public void loadWidgets(Collection<FacePG002TabEntity> srcList) {
        loadKit(srcList,
                FacePG002TabEntity::getId,
                FacePG002TabEntity::getWidgets,
                FacePG002TabEntity::setWidgets,
                facePG002TabWidgetRepository::findByFacePG002TabIdInAndActiveTrue,
                FacePG002TabWidgetEntity::getId,
                FacePG002TabWidgetEntity::getFacePG002TabId,
                FacePG002TabWidgetEntity::setFacePG002Tab);
    }

    @Override
    public List<FacePG002TabWidgetEntity> getVariants(UUID of) {
        return facePG002TabWidgetRepository.findByFacePG002TabIdInAndActiveTrue(Collections.singleton(of));
    }

    public void loadWidgetFaces(FacePG002TabWidgetEntity src) throws ServiceException {
        loadWidgetFaces(Collections.singletonList(src));
    }

    public void loadWidgetFaces(Collection<FacePG002TabWidgetEntity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FacePG002TabWidgetEntity::getWidgetFaceId,
                FacePG002TabWidgetEntity::getWidgetFace,
                FacePG002TabWidgetEntity::setWidgetFace);
    }
}
