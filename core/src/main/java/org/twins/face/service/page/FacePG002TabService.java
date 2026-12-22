package org.twins.face.service.page;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.service.face.FaceCounterBadgeService;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.face.dao.page.pg002.FacePG002Entity;
import org.twins.face.dao.page.pg002.FacePG002TabEntity;
import org.twins.face.dao.page.pg002.FacePG002TabRepository;
import org.twins.face.domain.page.pg002.FacePG002TabConfig;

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
    private final FaceCounterBadgeService faceCounterBadgeService;
    private final FacePG002TabWidgetService facePG002TabWidgetService;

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

    /**
     * Resolves the tab tree of the page for the current request context — the model the tab mapper converts:
     * the root tabs valid for the twin, sorted by order, each with its widgets, its nested tabs and its
     * counter badge. Part of the assembly of the page config ({@code FacePG002Service.getConfig}).
     */
    public List<FacePG002TabConfig> getTabConfigs(FacePG002Entity page) throws ServiceException {
        loadTabs(page);
        return tabConfigs(page.getTabs());
    }

    /**
     * Wraps the valid tabs of one level, sorted as given, with their widget rows valid for the twin. The widget
     * kits are loaded with one query for the whole level; the valid widget rows of a tab are then filtered from
     * its kit without a query.
     */
    private List<FacePG002TabConfig> tabConfigsWithWidgets(List<FacePG002TabEntity> validTabs) throws ServiceException {
        facePG002TabWidgetService.loadWidgets(validTabs);
        List<FacePG002TabConfig> tabConfigs = new ArrayList<>(validTabs.size());
        for (FacePG002TabEntity tab : validTabs)
            tabConfigs.add(new FacePG002TabConfig()
                    .setConfig(tab)
                    .setWidgets(facePG002TabWidgetService.filterVariants(tab.getWidgets())));
        return tabConfigs;
    }

    /**
     * Resolves one level of tabs together with everything below it. Per level: the rows valid for the twin,
     * sorted by order, with their widgets; the children kits — one query for the whole level; the counter of
     * every row counted from its own saved search; the level below resolved the same way; and only then the
     * aggregate counters, as the sum of the direct children counters. A row hidden by its variant rule leaves
     * the tree together with its subtree and contributes nothing to the counter of its parent. The tree is
     * loop-free (parent cycles are rejected by the face_pg002_tab hierarchy tree triggers), so the recursion
     * needs no depth guard. The kit of the level is loaded by the caller: {@link #loadTabs} for the root level,
     * {@link #loadChildren} for the levels below.
     */
    private List<FacePG002TabConfig> tabConfigs(Kit<FacePG002TabEntity, UUID> tabs) throws ServiceException {
        List<FacePG002TabEntity> validTabs = filterVariantsSorted(tabs);
        loadChildren(validTabs);
        faceCounterBadgeService.loadCounters(validTabs);
        List<FacePG002TabConfig> tabConfigs = tabConfigsWithWidgets(validTabs);
        for (int i = 0; i < validTabs.size(); i++) {
            FacePG002TabEntity tab = validTabs.get(i);
            List<FacePG002TabConfig> children = tabConfigs(tab.getChildren()); // the whole subtree, its counters filled
            faceCounterBadgeService.aggregateCounter(tab);                    // after children counters are filled
            tabConfigs.get(i)
                    .setChildren(children)
                    .setCounter(tab.getCounter());
        }
        return tabConfigs;
    }
}
