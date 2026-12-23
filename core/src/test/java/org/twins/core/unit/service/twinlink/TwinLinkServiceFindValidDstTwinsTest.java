package org.twins.core.unit.service.twinlink;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.PaginationResult;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.LTreeUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.twins.core.dao.datalist.DataListRepository;
import org.twins.core.dao.domain.DomainTypeTwinClassOwnerTypeRepository;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.link.LinkRepository;
import org.twins.core.dao.permission.PermissionRepository;
import org.twins.core.dao.recompute.TwinRecomputeOnActionRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinLinkRepository;
import org.twins.core.dao.twin.TwinRepository;
import org.twins.core.dao.twinclass.TwinClassCounterRegisterRepository;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassRepository;
import org.twins.core.dao.twinclass.TwinClassSchemaMapRepository;
import org.twins.core.dao.twinclass.TwinClassSchemaRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.service.TwinChangesService;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.datalist.DataListService;
import org.twins.core.service.domain.DomainService;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.history.HistoryService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twin.*;
import org.twins.core.service.twinclass.TwinClassFreezeService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinflow.TwinflowService;
import org.twins.core.service.twinlink.TwinLinkService;
import org.twins.core.service.twinstatus.TwinStatusService;
import org.twins.core.service.user.UserService;

import java.lang.reflect.Field;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * {@link TwinLinkService#findValidDstTwins} backs both "valid twins for a link" endpoints:
 * {@code /private/twin_class/{twinClassId}/link/{linkId}/valid_twins/v1} (a link field of a create form) and
 * {@code /private/twin/{twinId}/link/{linkId}/valid_twins/v1}. The class legs of a {@link LinkEntity} are
 * {@code @Transient} (SpecOnly migration) and are filled only by {@link LinkService#loadTwinClasses(Collection)}.
 * Regression test: for a forward link the search used to read {@code linkEntity.getDstTwinClass()} without that
 * load. The leg is null unless another request has filled it on the same cached instance, so the endpoints failed
 * with an NPE inside {@code TwinClassService.loadExtendsHierarchyChildClasses}. {@link TwinLinkService},
 * {@link LinkService} and {@link TwinClassService} are real on purpose: a mocked link service cannot see a missing load.
 */
class TwinLinkServiceFindValidDstTwinsTest {

    private final UUID domainId = UUID.randomUUID();
    /**
     * All twin classes of the domain. {@code findByDomainIdAndExtendsHierarchyContains} is answered with the whole
     * map — the real {@code loadExtendsHierarchyChildClasses} filters it by the extends hierarchy itself.
     */
    private final Map<UUID, TwinClassEntity> classesById = new HashMap<>();

    private TwinClassRepository twinClassRepository;
    private LinkRepository linkRepository;
    private TwinService twinService;
    private TwinSearchService twinSearchService;
    private TwinLinkService twinLinkService;
    private LinkEntity link;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        AuthService authService = mock(AuthService.class);
        ApiUser apiUser = mock(ApiUser.class);
        when(authService.getApiUser()).thenReturn(apiUser);
        when(apiUser.getDomainId()).thenReturn(domainId);
        EntitySmartService entitySmartService = new EntitySmartService();
        CacheManager cacheManager = mock(CacheManager.class); // no cache: every read goes to the mocked repository

        twinClassRepository = mock(TwinClassRepository.class);
        when(twinClassRepository.findById(any(UUID.class))).thenAnswer(invocation -> {
            UUID id = invocation.getArgument(0);
            return Optional.ofNullable(classesById.get(id));
        });
        when(twinClassRepository.findAllById(anyCollection())).thenAnswer(invocation -> {
            List<TwinClassEntity> ret = new ArrayList<>();
            for (UUID id : (Iterable<UUID>) invocation.getArgument(0)) {
                TwinClassEntity entity = classesById.get(id);
                if (entity != null)
                    ret.add(entity);
            }
            return ret;
        });
        when(twinClassRepository.findByDomainIdAndExtendsHierarchyContains(eq(domainId), anyString()))
                .thenAnswer(invocation -> new ArrayList<>(classesById.values()));

        twinService = mock(TwinService.class);
        twinSearchService = mock(TwinSearchService.class);
        TwinClassService twinClassService = new TwinClassService(
                mock(TwinRepository.class),
                twinClassRepository,
                mock(TwinClassCounterRegisterRepository.class),
                mock(TwinClassSchemaRepository.class),
                mock(TwinClassSchemaMapRepository.class),
                mock(TwinClassFieldService.class),
                mock(TwinClassFreezeService.class),
                entitySmartService,
                mock(I18nService.class),
                mock(DataListRepository.class),
                mock(PermissionRepository.class),
                mock(DomainTypeTwinClassOwnerTypeRepository.class),
                mock(ResourceService.class),
                mock(PermissionService.class),
                mock(TwinStatusService.class),
                mock(TwinflowService.class),
                mock(DomainService.class),
                authService,
                mock(TwinMarkerService.class),
                mock(TwinTagService.class),
                mock(TwinFlavorService.class),
                mock(DataListService.class),
                twinService,
                mock(FaceService.class),
                mock(TwinRecomputeOnActionRepository.class));
        // the inherited finders read the fields of the base class, shadowed by the subclass' own ones
        injectBaseField(twinClassService, "entitySmartService", entitySmartService);
        injectBaseField(twinClassService, "authService", authService);
        injectBaseField(twinClassService, "cacheManager", cacheManager);

        linkRepository = mock(LinkRepository.class);
        LinkService linkService = new LinkService(
                linkRepository,
                twinClassService,
                mock(UserService.class),
                entitySmartService,
                mock(I18nService.class),
                mock(TwinLinkService.class), // circular dependency, resolved with @Lazy in production
                mock(TwinRepository.class),
                authService,
                mock(FeaturerService.class),
                mock(TwinLinkRepository.class),
                cacheManager);
        injectBaseField(linkService, "entitySmartService", entitySmartService);
        injectBaseField(linkService, "authService", authService);
        injectBaseField(linkService, "cacheManager", cacheManager);

        twinLinkService = new TwinLinkService(
                linkService,
                twinClassService,
                mock(TwinLinkRepository.class),
                mock(TwinSortOrderService.class),
                twinService,
                twinSearchService,
                mock(TwinHeadService.class),
                authService,
                entitySmartService,
                mock(HistoryService.class),
                mock(TwinChangesService.class),
                mock(FeaturerService.class),
                mock(UserService.class));
    }

    @Test
    void forwardLink_byTwinClass_searchIsLimitedToLinkDstClassAndItsDescendants() throws Exception {
        TwinClassEntity forClass = twinClass(null);
        TwinClassEntity dstClass = twinClass(null);
        TwinClassEntity dstChild = twinClass(dstClass);
        TwinClassEntity dstGrandChild = twinClass(dstChild);
        twinClass(null); // a class outside of the dst hierarchy
        givenLink(forClass, dstClass);
        PaginationResult<TwinEntity> expected = searchResult();
        BasicSearch search = new BasicSearch();
        SimplePagination pagination = new SimplePagination().setOffset(0).setLimit(10);

        PaginationResult<TwinEntity> actual = twinLinkService.findValidDstTwins(forClass.getId(), link.getId(), null, search, pagination);

        assertSame(expected, actual);
        assertEquals(Set.of(dstClass.getId(), dstChild.getId(), dstGrandChild.getId()), search.getTwinClassIdList());
        assertNull(search.getTwinClassIdExcludeList());
        // the hierarchy is expanded for the link's dst class, in the caller's domain
        verify(twinClassRepository).findByDomainIdAndExtendsHierarchyContains(domainId, LTreeUtils.matchInTheMiddle(dstClass.getId()));
        // the link class legs are loaded with one batch read
        verify(twinClassRepository, times(1)).findAllById(argThat(ids -> {
            Set<UUID> requested = new HashSet<>();
            ids.forEach(requested::add);
            return requested.equals(Set.of(forClass.getId(), dstClass.getId()));
        }));
        verify(twinSearchService).search(same(search), same(pagination));
    }

    @Test
    void forwardLink_byTwin_searchIsLimitedToLinkDstClassAndItsDescendants() throws Exception {
        TwinClassEntity srcClass = twinClass(null);
        TwinClassEntity twinClass = twinClass(srcClass); // the twin's own class inherits the link
        TwinClassEntity dstClass = twinClass(null);
        TwinClassEntity dstChild = twinClass(dstClass);
        givenLink(srcClass, dstClass);
        TwinEntity twin = new TwinEntity().setId(UUID.randomUUID()).setTwinClassId(twinClass.getId()).setTwinClass(twinClass);
        when(twinService.findEntitySafe(twin.getId())).thenReturn(twin);
        searchResult();
        BasicSearch search = new BasicSearch();

        twinLinkService.findValidDstTwins(twin.getId(), link.getId(), search, new SimplePagination());

        assertEquals(Set.of(dstClass.getId(), dstChild.getId()), search.getTwinClassIdList());
    }

    @Test
    void backwardLink_searchIsLimitedToTwinClassAndItsDescendants() throws Exception {
        TwinClassEntity forClass = twinClass(null); // the link's destination: the form opens it "backwards"
        TwinClassEntity forChild = twinClass(forClass);
        TwinClassEntity srcClass = twinClass(null);
        givenLink(srcClass, forClass);
        searchResult();
        BasicSearch search = new BasicSearch();

        twinLinkService.findValidDstTwins(forClass.getId(), link.getId(), null, search, new SimplePagination());

        assertEquals(Set.of(forClass.getId(), forChild.getId()), search.getTwinClassIdList());
    }

    private PaginationResult<TwinEntity> searchResult() throws ServiceException {
        PaginationResult<TwinEntity> expected = new PaginationResult<>();
        when(twinSearchService.search(any(BasicSearch.class), any(SimplePagination.class))).thenReturn(expected);
        return expected;
    }

    private void givenLink(TwinClassEntity srcClass, TwinClassEntity dstClass) {
        link = new LinkEntity()
                .setId(UUID.randomUUID())
                .setDomainId(domainId)
                .setSrcTwinClassId(srcClass.getId())
                .setDstTwinClassId(dstClass.getId());
        when(linkRepository.findById(link.getId())).thenReturn(Optional.of(link));
    }

    /**
     * A new class of the domain extending the given parent ({@code null} for a root). The extends hierarchy tree is
     * the full chain root → self, as in the database: the entity derives its ancestors from that tree alone.
     */
    private TwinClassEntity twinClass(TwinClassEntity parent) {
        UUID id = UUID.randomUUID();
        String ownNode = LTreeUtils.convertToLTreeFormat(id);
        TwinClassEntity twinClass = new TwinClassEntity()
                .setId(id)
                .setDomainId(domainId)
                .setExtendsHierarchyTree(parent == null ? ownNode : parent.getExtendsHierarchyTree() + "." + ownNode);
        classesById.put(id, twinClass);
        return twinClass;
    }

    private static void injectBaseField(Object target, String name, Object value) throws Exception {
        Field field = EntitySecureFindServiceImpl.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
