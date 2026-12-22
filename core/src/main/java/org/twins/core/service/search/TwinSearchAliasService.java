package org.twins.core.service.search;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.CollectionUtils;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.dao.search.TwinSearchAliasRepository;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.search.SearchByAlias;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.twin.detector.SearchDetector;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.service.twin.TwinSearchService;

import java.util.*;
import java.util.function.Function;

/**
 * Saved-search aliases ({@code twin_search_alias}): a stable domain-owned alias that resolves to
 * one or several saved twin searches at runtime through a {@link SearchDetector} featurer.
 * This service is the dispatcher: it detects the searches behind the alias and hands execution to
 * {@link TwinSearchConfigService} (a single detected search runs its executor pipeline) or merges
 * several detected searches into one in-memory page via {@link TwinSearchService} (per-search
 * sorting is not resolved on the merged path — the merged result is sorted in memory).
 */
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@Slf4j
@RequiredArgsConstructor
public class TwinSearchAliasService extends EntitySecureFindServiceImpl<TwinSearchAliasEntity> {
    private final TwinSearchAliasRepository twinSearchAliasRepository;
    private final TwinSearchRepository twinSearchRepository;
    private final TwinSearchConfigService twinSearchConfigService;
    private final TwinSearchService twinSearchService;

    @Override
    public CrudRepository<TwinSearchAliasEntity, UUID> entityRepository() {
        return twinSearchAliasRepository;
    }

    @Override
    public Function<TwinSearchAliasEntity, UUID> entityGetIdFunction() {
        return TwinSearchAliasEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinSearchAliasEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // NULL domain_id = global (system) alias, readable cross-domain
        return checkDomainAccessDenied(entity.getDomainId(), entity.logShort(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(TwinSearchAliasEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    /**
     * Detects the saved searches behind the alias: the alias is looked up in the current domain,
     * then the alias's {@link SearchDetector} featurer picks the applicable searches out of all
     * searches registered under it.
     */
    public List<TwinSearchEntity> detectSearches(String searchAliasId) throws ServiceException {
        TwinSearchAliasEntity twinSearchAliasEntity = twinSearchAliasRepository.findByDomainIdAndAlias(authService.getApiUser().getDomainId(), searchAliasId);
        if (twinSearchAliasEntity == null)
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_ALIAS_UNKNOWN);
        List<TwinSearchEntity> twinSearchEntityList = twinSearchRepository.findByTwinSearchAliasId(twinSearchAliasEntity.getId());
        if (twinSearchEntityList == null)
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_ALIAS_UNKNOWN);
        SearchDetector searchDetector = featurerService.getFeaturer(twinSearchAliasEntity.getTwinSearchDetectorFeaturerId(), SearchDetector.class);
        List<TwinSearchEntity> detectedSearches = searchDetector.detect(twinSearchAliasEntity, twinSearchEntityList);
        if (CollectionUtils.isEmpty(detectedSearches))
            throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT, "no searches detected");
        return detectedSearches; // hope we will get only single value here, otherwise we will get problems with sorting and pagination
    }

    /**
     * Executes the search behind the alias. A single detected search goes to
     * {@link TwinSearchConfigService} (its own executor pipeline, client sorts applied); several
     * detected searches are expanded to basic searches and merged in memory by
     * {@link TwinSearchService} (sorts are ignored on this path).
     */
    public PaginationResult<TwinEntity> findTwinsByAlias(SearchByAlias searchByAlias, SimplePagination pagination) throws ServiceException {
        List<TwinSearchEntity> searchEntities = detectSearches(searchByAlias.getAlias());
        if (searchEntities.size() == 1)
            return twinSearchConfigService.findTwins(searchEntities.getFirst(), searchByAlias.getParams(), searchByAlias.getNarrow(), searchByAlias.getSorts(), pagination);
        return twinSearchService.findTwins(toBasicSearches(searchEntities, searchByAlias.getParams(), searchByAlias.getNarrow()), searchByAlias.getSorts(), pagination);
    }

    /**
     * Counts twins for every alias in the map (key = alias, value = params/narrow). A single
     * detected search is counted through its own executor; several are expanded and counted by
     * the free-search multi-count.
     */
    public Map<String, Long> countByAliasInBatch(Map<String, SearchByAlias> searchMap) throws ServiceException {
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<String, SearchByAlias> entry : searchMap.entrySet()) {
            List<TwinSearchEntity> searchEntities = detectSearches(entry.getKey());
            if (searchEntities.size() == 1)
                result.put(entry.getKey(), twinSearchConfigService.countConfigured(searchEntities.getFirst(), entry.getValue().getParams(), entry.getValue().getNarrow()));
            else
                result.put(entry.getKey(), twinSearchService.count(toBasicSearches(searchEntities, entry.getValue().getParams(), entry.getValue().getNarrow())));
        }
        return result;
    }

    private List<BasicSearch> toBasicSearches(List<TwinSearchEntity> searchEntities, Map<String, String> namedParamsMap, BasicSearch narrowSearch) throws ServiceException {
        List<BasicSearch> basicSearches = new ArrayList<>();
        for (TwinSearchEntity twinSearchEntity : searchEntities)
            basicSearches.add(twinSearchConfigService.toBasicSearch(twinSearchEntity, namedParamsMap, narrowSearch));
        return basicSearches;
    }
}
