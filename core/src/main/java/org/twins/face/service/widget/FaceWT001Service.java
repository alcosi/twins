package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.classfield.finder.FieldFinder;
import org.twins.core.holder.EntityRequestCacheHolder;
import org.twins.core.service.context.ContextService;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.face.dao.widget.wt001.FaceWT001ColumnRepository;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001Repository;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001Service extends FacePointedService<FaceWT001Entity> {
    /** Request cache prefix (FaceWT001Entity namespace) for search params collected from the widget's context (batch-loaded, no N+1). */
    private static final String SEARCH_PARAMS_CACHE_PREFIX = "searchParams:";

    private final FaceWT001Repository faceWT001Repository;
    private final FaceWT001ColumnRepository faceWT001ColumnRepository;
    private final FaceService faceService;
    private final ContextService contextService;
    private final TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;

    @Override
    public CrudRepository<FaceWT001Entity, UUID> entityRepository() {
        return faceWT001Repository;
    }

    @Override
    public Function<FaceWT001Entity, UUID> entityGetIdFunction() {
        return FaceWT001Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT001Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001Entity> getVariants(UUID of) {
        return faceWT001Repository.findByFaceId(of);
    }

    public void loadModalFaces(FaceWT001Entity src) throws ServiceException {
        loadModalFaces(Collections.singletonList(src));
    }

    public void loadModalFaces(Collection<FaceWT001Entity> srcCollection) throws ServiceException {
        faceService.load(srcCollection,
                FaceWT001Entity::getModalFaceId,
                FaceWT001Entity::getModalFace,
                FaceWT001Entity::setModalFace);
    }

    public void loadGroupByTwinClassFieldSearch(FaceWT001Entity src) throws ServiceException {
        loadGroupByTwinClassFieldSearch(Collections.singletonList(src));
    }

    public void loadGroupByTwinClassFieldSearch(Collection<FaceWT001Entity> srcCollection) throws ServiceException {
        twinClassFieldSearchConfigService.load(srcCollection,
                FaceWT001Entity::getGroupByTwinClassFieldSearchId,
                FaceWT001Entity::getGroupByTwinClassFieldSearch,
                FaceWT001Entity::setGroupByTwinClassFieldSearch);
    }

    /**
     * Executes the widget's configured group-by field search ({@code face_wt001.group_by_twin_class_field_search_id})
     * with the pointed twin params (same mechanism as FaceWT006Service.loadFields). Returns {@code null} when
     * no search is configured — so the caller can distinguish "grouping not configured" from "configured,
     * but no field matches".
     */
    public List<TwinClassFieldEntity> loadGroupByTwinClassFields(PointedFace<FaceWT001Entity> pointedFace) throws ServiceException {
        if (pointedFace.getConfig().getGroupByTwinClassFieldSearchId() == null) {
            return null;
        }
        Map<String, String> params = new HashMap<>();
        params.put(FieldFinder.PARAM_CURRENT_TWIN_ID, pointedFace.getTargetTwin().getId().toString());
        params.put(FieldFinder.PARAM_CURRENT_TWIN_CLASS_ID, pointedFace.getTargetTwin().getTwinClassId().toString());
        return twinClassFieldSearchConfigService.findConfigured(pointedFace.getConfig().getGroupByTwinClassFieldSearchId(), params, null, SimplePagination.FRIENDLY).getList();
    }

    /**
     * Bulk-collects search params from the widgets' contexts ({@code face_wt001.context_id}) for the
     * current request twin — one {@code collectContextsForTwin} call for the whole collection (collector
     * configs shared by several widgets run once) — and puts them into the request cache
     * (see {@link #getSearchParams}). Widgets whose context collected nothing get an EMPTY map cached,
     * so {@link #getSearchParams} will not re-collect them.
     */
    public void loadSearchParams(Collection<FaceWT001Entity> srcCollection) throws ServiceException {
        Set<UUID> contextIds = new HashSet<>();
        for (FaceWT001Entity src : srcCollection) {
            if (src.getContextId() != null) {
                contextIds.add(src.getContextId());
            }
        }
        if (contextIds.isEmpty()) {
            return;
        }
        TwinEntity currentTwin = faceService.getRequestFacePointers().getCurrentTwin();
        if (currentTwin == null) {
            throw new ServiceException(ErrorCodeTwins.POINTER_ON_NULL, "configured search context requires a current twin");
        }
        Map<UUID, Map<String, String>> searchParamsByContextId = contextService.collectContextsForTwin(contextIds, currentTwin);
        for (FaceWT001Entity src : srcCollection) {
            if (src.getContextId() != null) {
                EntityRequestCacheHolder.put(FaceWT001Entity.class, SEARCH_PARAMS_CACHE_PREFIX + src.getId(),
                        searchParamsByContextId.getOrDefault(src.getContextId(), Map.of()));
            }
        }
    }

    /**
     * Search params of the widget from the request cache; on a miss (single-entity convert path —
     * map() runs without beforeCollectionConversion) collects just this widget's params — no batch
     * to leverage.
     */
    public Map<String, String> getSearchParams(FaceWT001Entity src) throws ServiceException {
        if (src.getContextId() == null) {
            return null;
        }
        Map<String, String> searchParams = EntityRequestCacheHolder.get(FaceWT001Entity.class, SEARCH_PARAMS_CACHE_PREFIX + src.getId());
        if (searchParams == null) {
            loadSearchParams(List.of(src));
            searchParams = EntityRequestCacheHolder.get(FaceWT001Entity.class, SEARCH_PARAMS_CACHE_PREFIX + src.getId());
        }
        return searchParams;
    }
}
