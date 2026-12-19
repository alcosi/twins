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

import java.util.*;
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
        return facePG002TabRepository.findByFacePG002Id(of);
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
                facePG002TabRepository::findByFacePG002IdInAndParentFaceTabIdIsNullOrderByOrderAsc,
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
                facePG002TabRepository::findByParentFaceTabIdInOrderByOrderAsc,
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

    public void loadCounters(FacePG002TabEntity src) {
        loadCounters(Collections.singletonList(src));
    }

    /**
     * Fills the transient counter badge for every tab with counterTwinSearchId set. Each distinct
     * search is counted once through the configured pipeline (the header is resolved inside);
     * tabs without a configured search keep counter null. A failing search degrades to a null
     * counter (logged) instead of failing the whole page request. Tabs with counterAggregate
     * are resolved separately by {@link #aggregateCounter}, after children counters are filled.
     */
    public void loadCounters(Collection<FacePG002TabEntity> srcList) {
        Map<UUID, Long> counts = new HashMap<>();
        for (FacePG002TabEntity tab : srcList) {
            if (tab.getCounter() != null)
                continue;
            UUID searchId = tab.getCounterTwinSearchId();
            if (searchId == null)
                continue;
            if (!counts.containsKey(searchId))
                counts.put(searchId, countSafely(searchId));
            tab.setCounter(counts.get(searchId));
        }
    }

    private Long countSafely(UUID searchId) {
        try {
            return twinSearchConfigService.countConfigured(searchId, null, null);
        } catch (Exception e) {
            log.warn("Counter badge failed for twin search {}: {}", searchId, e.getMessage());
            return null;
        }
    }

    /**
     * Computes the counter badge as the sum of direct children counters, for tabs with
     * counterAggregate enabled and no own counterTwinSearchId (an own search always wins).
     * Must be called after children counters are already filled (i.e. after the children
     * collection was processed by the mapper), so no extra DB queries are needed here.
     * The badge stays null when no child produced a counter.
     */
    public void aggregateCounter(FacePG002TabEntity src) {
        if (src.getCounter() != null
                || src.getCounterTwinSearchId() != null
                || !Boolean.TRUE.equals(src.getCounterAggregate())
                || src.getChildren() == null)
            return;
        long sum = 0;
        boolean any = false;
        for (FacePG002TabEntity child : src.getChildren()) {
            if (child.getCounter() != null) {
                sum += child.getCounter();
                any = true;
            }
        }
        if (any)
            src.setCounter(sum);
    }
}
