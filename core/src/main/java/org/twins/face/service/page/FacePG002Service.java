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
import org.twins.face.dao.page.pg002.FacePG002Repository;
import org.twins.face.domain.page.pg002.FacePG002Config;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FacePG002Service extends FaceVariantsService<FacePG002Entity> {
    private final FacePG002Repository facePG001Repository;
    private final FaceService faceService;
    private final FacePG002WidgetService facePG002WidgetService;
    private final FacePG002TabService facePG002TabService;

    @Override
    public CrudRepository<FacePG002Entity, UUID> entityRepository() {
        return facePG001Repository;
    }

    @Override
    public Function<FacePG002Entity, UUID> entityGetIdFunction() {
        return FacePG002Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FacePG002Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FacePG002Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FacePG002Entity> getVariants(UUID of) {
        return facePG001Repository.findByFaceId(of);
    }

    /**
     * Resolves the PG002 page variant for the current request context — the model the page mapper converts:
     * the page row with its page-level widgets and its tab tree, everything valid for the twin.
     */
    public FacePG002Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FacePG002Entity page = findSingleVariant(faceId, currentTwinId);
        facePG002WidgetService.loadWidgets(page);
        return new FacePG002Config()
                .setConfig(page)
                .setWidgets(facePG002WidgetService.filterVariants(page.getWidgets()))
                .setTabs(facePG002TabService.getTabConfigs(page));
    }

    public void loadFace(FacePG002Entity src) throws ServiceException {
        loadFace(Collections.singletonList(src));
    }

    public void loadFace(Collection<FacePG002Entity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FacePG002Entity::getFaceId,
                FacePG002Entity::getFace,
                FacePG002Entity::setFace);
    }
}
