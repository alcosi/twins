package org.twins.core.integration.service.twin;

import jakarta.persistence.EntityManager;
import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.base.BaseIntegrationTest;
import org.twins.core.dao.datalist.DataListEntity;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.datalist.DataListOptionRepository;
import org.twins.core.dao.datalist.DataListRepository;
import org.twins.core.dao.domain.DomainEntity;
import org.twins.core.dao.domain.DomainRepository;
import org.twins.core.dao.idp.IdentityProviderEntity;
import org.twins.core.dao.idp.IdentityProviderRepository;
import org.twins.core.dao.permission.PermissionSchemaEntity;
import org.twins.core.dao.permission.PermissionSchemaRepository;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.*;
import org.twins.core.dao.twinflow.TwinflowSchemaEntity;
import org.twins.core.dao.twinflow.TwinflowSchemaRepository;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.user.UserRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.BasicSearch;
import org.twins.core.domain.twin.*;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.enums.domain.DomainStatus;
import org.twins.core.enums.domain.DomainType;
import org.twins.core.enums.status.StatusType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.enums.user.UserStatus;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;
import org.twins.core.service.twin.TwinGroupedSearchService;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * End-to-end contract of the grouped twin search on a real PostgreSQL: kit-backed base levels
 * (tags, markers), the flavor base level on its post-migration typer, member sort composition with
 * the id ASC tie breaker, and the MAX_TWINS overflow guard.
 */
@Transactional
public class TwinGroupedSearchIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private TwinGroupedSearchService groupedSearchService;
    @Autowired
    private TwinRepository twinRepository;
    @Autowired
    private TwinStatusRepository twinStatusRepository;
    @Autowired
    private TwinClassRepository twinClassRepository;
    @Autowired
    private DomainRepository domainRepository;
    @Autowired
    private IdentityProviderRepository identityProviderRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PermissionSchemaRepository permissionSchemaRepository;
    @Autowired
    private TwinflowSchemaRepository twinflowSchemaRepository;
    @Autowired
    private TwinClassSchemaRepository twinClassSchemaRepository;
    @Autowired
    private TwinClassFieldRepository twinClassFieldRepository;
    @Autowired
    private TwinTagRepository twinTagRepository;
    @Autowired
    private TwinMarkerRepository twinMarkerRepository;
    @Autowired
    private DataListRepository dataListRepository;
    @Autowired
    private DataListOptionRepository dataListOptionRepository;
    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private PermissionService permissionService;

    private UUID userId;
    private UUID domainId;
    private TwinClassEntity twinClass;
    private UUID twinStatusId;
    private UUID optionAId;
    private UUID optionBId;

    private void stubApiUser(UUID domainId, UserEntity user) throws ServiceException {
        ApiUser apiUser = Mockito.mock(ApiUser.class);
        Mockito.when(apiUser.getDomain()).thenReturn(new DomainEntity().setId(domainId));
        Mockito.when(apiUser.getUser()).thenReturn(user);
        Mockito.when(apiUser.getDomainId()).thenReturn(domainId);
        Mockito.when(apiUser.getLocale()).thenReturn(Locale.ENGLISH);
        Mockito.when(authService.getApiUser()).thenReturn(apiUser);
        // keep the search on the light class-with-domain path, without permission grants
        Mockito.when(permissionService.currentUserHasPermission(Mockito.any(Permissions.class))).thenReturn(true);
    }

    @BeforeEach
    public void setupData() {
        userId = UUID.randomUUID();
        UserEntity user = new UserEntity()
                .setId(userId)
                .setName("Test User")
                .setEmail("test_" + userId + "@example.com")
                .setUserStatusId(UserStatus.ACTIVE);
        userRepository.save(user);

        UUID idpId = UUID.randomUUID();
        identityProviderRepository.save(new IdentityProviderEntity()
                .setId(idpId)
                .setName("Test IDP")
                .setStatus(IdentityProviderEntity.IdentityProviderStatus.ACTIVE)
                .setTrustorFeaturerId(3501));

        UUID permSchemaId = UUID.fromString("00000000-0000-0000-0012-000000000001");
        permissionSchemaRepository.save(new PermissionSchemaEntity().setId(permSchemaId).setCreatedByUserId(userId).setName("System Perm"));

        UUID flowSchemaId = UUID.fromString("00000000-0000-0000-0013-000000000001");
        twinflowSchemaRepository.save(new TwinflowSchemaEntity().setId(flowSchemaId).setCreatedByUserId(userId).setName("System Flow"));

        UUID classSchemaId = UUID.fromString("00000000-0000-0000-0014-000000000001");
        twinClassSchemaRepository.save(new TwinClassSchemaEntity().setId(classSchemaId).setCreatedByUserId(userId).setName("System Class Schema"));

        domainId = UUID.randomUUID();

        twinClass = new TwinClassEntity()
                .setId(UUID.randomUUID())
                .setDomainId(null) // break the circularity, then set the real domain below
                .setKey("TEST_GROUPED_SEARCH_CLASS")
                .setOwnerType(OwnerType.SYSTEM)
                .setCreatedByUserId(userId)
                .setAssigneeRequired(false)
                .setSegment(false)
                .setAbstractt(false)
                .setHasSegment(false)
                .setHasDynamicMarkers(false)
                .setUniqueName(false)
                .setHeadHierarchyCounterDirectChildren(0)
                .setExtendsHierarchyCounterDirectChildren(0)
                .setTwinCounter(0)
                .setPermissionSchemaSpace(false)
                .setTwinflowSchemaSpace(false)
                .setTwinClassSchemaSpace(false)
                .setAliasSpace(false);
        twinClassRepository.save(twinClass);
        entityManager.flush();

        domainRepository.save(new DomainEntity()
                .setId(domainId)
                .setKey("TEST_DOMAIN_" + domainId)
                .setName("Test Domain")
                .setDomainType(DomainType.basic)
                .setDomainStatusId(DomainStatus.ACTIVE)
                .setIdentityProviderId(idpId)
                .setPermissionSchemaId(permSchemaId)
                .setTwinflowSchemaId(flowSchemaId)
                .setTwinClassSchemaId(classSchemaId)
                .setAncestorTwinClassId(twinClass.getId())
                .setAttachmentsStorageUsedCount(0L)
                .setAttachmentsStorageUsedSize(0L)
                .setDomainUserInitiatorFeaturerId(3401)
                .setBusinessAccountInitiatorFeaturerId(3401));
        entityManager.flush();

        twinClass.setDomainId(domainId);
        twinClassRepository.save(twinClass);

        try {
            stubApiUser(domainId, user);
        } catch (ServiceException e) {
            throw new RuntimeException(e);
        }

        twinStatusId = UUID.randomUUID();
        twinStatusRepository.save(new TwinStatusEntity()
                .setId(twinStatusId)
                .setTwinClassId(twinClass.getId())
                .setKey("TEST_STATUS")
                .setType(StatusType.BASIC));

        // one option list serves tags, markers and flavors (all FK to data_list_option)
        UUID dataListId = UUID.randomUUID();
        dataListRepository.save(new DataListEntity()
                .setId(dataListId)
                .setKey("TEST_GROUPED_OPTIONS")
                .setDomainId(domainId)
                .setCreatedByUserId(userId));
        optionAId = UUID.randomUUID();
        optionBId = UUID.randomUUID();
        dataListOptionRepository.save(new DataListOptionEntity()
                .setId(optionAId)
                .setDataListId(dataListId)
                .setOption("OPT_A")
                .setOrder((short) 1));
        dataListOptionRepository.save(new DataListOptionEntity()
                .setId(optionBId)
                .setDataListId(dataListId)
                .setOption("OPT_B")
                .setOrder((short) 2));
        entityManager.flush();
    }

    @AfterEach
    public void cleanAuth() {
        authService.removeThreadLocalApiUser();
    }

    private TwinEntity baseTwin(UUID id, String name, long createdAtMillis) {
        return new TwinEntity()
                .setId(id)
                .setTwinClassId(twinClass.getId())
                .setTwinStatusId(twinStatusId)
                .setName(name)
                .setCreatedByUserId(userId)
                .setOwnerUserId(userId)
                .setCreatedAt(Timestamp.from(Instant.ofEpochMilli(createdAtMillis)));
    }

    private TwinGroupedSearch search(UUID... levelFieldIds) {
        List<TwinGroupLevel> levels = java.util.Arrays.stream(levelFieldIds)
                .map(id -> new TwinGroupLevel().setTwinClassFieldId(id))
                .toList();
        BasicSearch search = new BasicSearch();
        search.setTwinClassIdList(Set.of(twinClass.getId()));
        return new TwinGroupedSearch().setSearch(search).setLevels(levels);
    }

    private void tag(UUID twinId, UUID optionId) {
        twinTagRepository.save(new TwinTagEntity()
                .setTwinId(twinId)
                .setTagDataListOptionId(optionId)
                .setCreatedAt(Timestamp.from(Instant.now())));
    }

    private static List<Object> keysOf(List<TwinGroup> groups) {
        return groups.stream().map(TwinGroup::getKey).toList();
    }

    private static List<UUID> leafIds(TwinGroup group) {
        return group.getTwins().stream().map(TwinEntity::getId).toList();
    }

    @Test
    public void tagsLevelGroupsTwinsUnderEachOptionAndTheEmptyKey() throws Exception {
        TwinEntity t1 = baseTwin(UUID.randomUUID(), "tag-twin-1", 1000);
        TwinEntity t2 = baseTwin(UUID.randomUUID(), "tag-twin-2", 2000);
        TwinEntity t3 = baseTwin(UUID.randomUUID(), "tag-twin-3", 3000);
        twinRepository.saveAll(List.of(t1, t2, t3));
        tag(t1.getId(), optionAId);
        tag(t1.getId(), optionBId);
        tag(t2.getId(), optionAId);
        entityManager.flush();

        TwinGroupedSearchResult result = groupedSearchService.search(
                search(SystemIds.TwinClassField.Base.TAGS));

        // VALUE sort compares the option keys ("OPT_A" < "OPT_B"), the empty key is last
        assertEquals(List.of(optionAId, optionBId, null), keysOf(result.getSortedGroups()));
        // t1 rides in both option branches; the default member order is createdAt DESC
        assertEquals(List.of(t2.getId(), t1.getId()), leafIds(result.getSortedGroups().get(0)));
        assertEquals(List.of(t1.getId()), leafIds(result.getSortedGroups().get(1)));
        assertEquals(List.of(t3.getId()), leafIds(result.getSortedGroups().get(2)));
        assertEquals(2, result.getSortedGroups().get(0).getCount());
        assertEquals(1, result.getSortedGroups().get(1).getCount());
        assertEquals(1, result.getSortedGroups().get(2).getCount());
    }

    @Test
    public void markersLevelGroupsTwins() throws Exception {
        TwinEntity t1 = baseTwin(UUID.randomUUID(), "marker-twin-1", 1000);
        TwinEntity t2 = baseTwin(UUID.randomUUID(), "marker-twin-2", 2000);
        twinRepository.saveAll(List.of(t1, t2));
        twinMarkerRepository.save(new TwinMarkerEntity()
                .setTwinId(t1.getId())
                .setMarkerDataListOptionId(optionAId)
                .setCreatedAt(Timestamp.from(Instant.now())));
        entityManager.flush();

        TwinGroupedSearchResult result = groupedSearchService.search(
                search(SystemIds.TwinClassField.Base.MARKERS));

        assertEquals(List.of(optionAId, null), keysOf(result.getSortedGroups()));
        assertEquals(List.of(t1.getId()), leafIds(result.getSortedGroups().get(0)));
        assertEquals(List.of(t2.getId()), leafIds(result.getSortedGroups().get(1)));
    }

    @Test
    public void flavorLevelWorksOnThePostMigrationTyper() throws Exception {
        // bootstrap (the backfill source of truth) wires the flavor row to the new featurers
        TwinClassFieldEntity flavorField = twinClassFieldRepository
                .findById(SystemIds.TwinClassField.Base.FLAVOR_ID).orElseThrow();
        assertEquals(FeaturerTwins.ID_1359, flavorField.getFieldTyperFeaturerId().intValue());
        assertEquals(FeaturerTwins.ID_4111, flavorField.getTwinSorterFeaturerId().intValue());

        TwinEntity t1 = baseTwin(UUID.randomUUID(), "flavor-twin-1", 1000).setFlavorDataListOptionId(optionAId);
        TwinEntity t2 = baseTwin(UUID.randomUUID(), "flavor-twin-2", 2000).setFlavorDataListOptionId(optionBId);
        TwinEntity t3 = baseTwin(UUID.randomUUID(), "flavor-twin-3", 3000);
        twinRepository.saveAll(List.of(t1, t2, t3));
        entityManager.flush();

        TwinGroupedSearchResult result = groupedSearchService.search(
                search(SystemIds.TwinClassField.Base.FLAVOR_ID));

        assertEquals(List.of(optionAId, optionBId, null), keysOf(result.getSortedGroups()));
        assertEquals(List.of(t1.getId()), leafIds(result.getSortedGroups().get(0)));
        assertEquals(List.of(t2.getId()), leafIds(result.getSortedGroups().get(1)));
        assertEquals(List.of(t3.getId()), leafIds(result.getSortedGroups().get(2)));
    }

    @Test
    public void memberSortsComposeWithTheIdTieBreaker() throws Exception {
        // the tie pair w3/w4 shares createdAt: the id ASC tie breaker decides between them
        TwinEntity w1 = baseTwin(UUID.fromString("00000000-0000-0000-0000-000000000001"), "sort-twin-1", 1000);
        TwinEntity w2 = baseTwin(UUID.fromString("00000000-0000-0000-0000-000000000002"), "sort-twin-2", 3000);
        TwinEntity w3 = baseTwin(UUID.fromString("00000000-0000-0000-0000-000000000003"), "sort-twin-3", 2000);
        TwinEntity w4 = baseTwin(UUID.fromString("00000000-0000-0000-0000-000000000004"), "sort-twin-4", 2000);
        twinRepository.saveAll(List.of(w1, w2, w3, w4));
        entityManager.flush();

        TwinGroupedSearch grouped = search(SystemIds.TwinClassField.Base.STATUS_ID)
                .setMemberSorts(List.of(new TwinMemberSort()
                        .setFieldId(SystemIds.TwinClassField.Base.CREATED_AT)
                        .setDirection(SortDirection.DESC)));

        TwinGroupedSearchResult result = groupedSearchService.search(grouped);

        assertEquals(List.of(twinStatusId), keysOf(result.getSortedGroups()));
        assertEquals(List.of(w2.getId(), w3.getId(), w4.getId(), w1.getId()),
                leafIds(result.getSortedGroups().get(0)));
    }

    @Test
    public void overflowRejectsBeyondMaxTwins() throws Exception {
        List<TwinEntity> twins = new java.util.ArrayList<>();
        for (int i = 0; i < TwinGroupedSearchService.MAX_TWINS + 1; i++) {
            twins.add(baseTwin(UUID.randomUUID(), "overflow-twin-" + i, 1000 + i));
        }
        twinRepository.saveAll(twins);
        entityManager.flush();

        ServiceException exception = assertThrows(ServiceException.class,
                () -> groupedSearchService.search(search(SystemIds.TwinClassField.Base.STATUS_ID)));
        assertEquals(ErrorCodeTwins.SEARCH_RESULT_LIMIT_EXCEEDED.getCode(), exception.getErrorCode());
    }
}
