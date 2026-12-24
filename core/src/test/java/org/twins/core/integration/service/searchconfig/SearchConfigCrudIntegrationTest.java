package org.twins.core.integration.service.searchconfig;

import jakarta.persistence.EntityManager;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.pagination.SimplePagination;
import org.cambium.common.util.Ternary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.base.BaseIntegrationTest;
import org.twins.core.dao.domain.DomainEntity;
import org.twins.core.dao.domain.DomainRepository;
import org.twins.core.dao.idp.IdentityProviderEntity;
import org.twins.core.dao.idp.IdentityProviderRepository;
import org.twins.core.dao.permission.PermissionSchemaEntity;
import org.twins.core.dao.permission.PermissionSchemaRepository;
import org.twins.core.dao.search.TwinSearchAliasEntity;
import org.twins.core.dao.search.TwinSearchEntity;
import org.twins.core.dao.search.TwinSearchPredicateEntity;
import org.twins.core.dao.search.TwinSearchSortEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassRepository;
import org.twins.core.dao.twinclass.TwinClassSchemaEntity;
import org.twins.core.dao.twinclass.TwinClassSchemaRepository;
import org.twins.core.dao.twinflow.TwinflowSchemaEntity;
import org.twins.core.dao.twinflow.TwinflowSchemaRepository;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.user.UserRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.searchconfig.*;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.domain.DomainStatus;
import org.twins.core.enums.domain.DomainType;
import org.twins.core.enums.sort.TwinSearchAliasSortField;
import org.twins.core.enums.sort.TwinSearchConfigSortField;
import org.twins.core.enums.sort.TwinSearchPredicateSortField;
import org.twins.core.enums.sort.TwinSearchSortSortField;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.enums.user.UserStatus;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.search.*;
import org.twins.core.service.twin.TwinSearchConfigService;
import org.twins.core.dao.comment.TwinCommentSearchEntity;
import org.twins.core.dao.comment.TwinCommentSearchPredicateEntity;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;
import org.twins.core.dao.datalist.DataListOptionSearchPredicateEntity;
import org.twins.core.dao.twin.TwinStatusSearchEntity;
import org.twins.core.dao.twin.TwinStatusSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;
import org.twins.core.dao.twinclass.TwinClassFieldSearchPredicateEntity;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;
import org.twins.core.dao.twinclass.TwinClassSearchPredicateEntity;
import org.twins.core.dao.user.UserSearchEntity;
import org.twins.core.dao.user.UserSearchPredicateEntity;
import org.twins.core.dao.worklog.WorklogSearchEntity;
import org.twins.core.dao.worklog.WorklogSearchPredicateEntity;
import org.twins.core.domain.searchconfig.CommentSearchConfigCreate;
import org.twins.core.domain.searchconfig.CommentSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.CommentSearchConfigSearch;
import org.twins.core.domain.searchconfig.CommentSearchConfigUpdate;
import org.twins.core.domain.searchconfig.CommentSearchPredicateCreate;
import org.twins.core.domain.searchconfig.CommentSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.CommentSearchPredicateSearch;
import org.twins.core.domain.searchconfig.CommentSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigCreate;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigSearch;
import org.twins.core.domain.searchconfig.DataListOptionSearchConfigUpdate;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateCreate;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateSearch;
import org.twins.core.domain.searchconfig.DataListOptionSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigSearch;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchConfigUpdate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateSearch;
import org.twins.core.domain.searchconfig.TwinClassFieldSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigSearch;
import org.twins.core.domain.searchconfig.TwinClassSearchConfigUpdate;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateSearch;
import org.twins.core.domain.searchconfig.TwinClassSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigCreate;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigSearch;
import org.twins.core.domain.searchconfig.TwinStatusSearchConfigUpdate;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateCreate;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateSearch;
import org.twins.core.domain.searchconfig.TwinStatusSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.UserSearchConfigCreate;
import org.twins.core.domain.searchconfig.UserSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.UserSearchConfigSearch;
import org.twins.core.domain.searchconfig.UserSearchConfigUpdate;
import org.twins.core.domain.searchconfig.UserSearchPredicateCreate;
import org.twins.core.domain.searchconfig.UserSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.UserSearchPredicateSearch;
import org.twins.core.domain.searchconfig.UserSearchPredicateUpdate;
import org.twins.core.domain.searchconfig.WorklogSearchConfigCreate;
import org.twins.core.domain.searchconfig.WorklogSearchConfigDuplicate;
import org.twins.core.domain.searchconfig.WorklogSearchConfigSearch;
import org.twins.core.domain.searchconfig.WorklogSearchConfigUpdate;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateCreate;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateDuplicate;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateSearch;
import org.twins.core.domain.searchconfig.WorklogSearchPredicateUpdate;
import org.twins.core.enums.sort.CommentSearchConfigSortField;
import org.twins.core.enums.sort.CommentSearchPredicateSortField;
import org.twins.core.enums.sort.DataListOptionSearchConfigSortField;
import org.twins.core.enums.sort.DataListOptionSearchPredicateSortField;
import org.twins.core.enums.sort.TwinClassFieldSearchConfigSortField;
import org.twins.core.enums.sort.TwinClassFieldSearchPredicateSortField;
import org.twins.core.enums.sort.TwinClassSearchConfigSortField;
import org.twins.core.enums.sort.TwinClassSearchPredicateSortField;
import org.twins.core.enums.sort.TwinStatusSearchConfigSortField;
import org.twins.core.enums.sort.TwinStatusSearchPredicateSortField;
import org.twins.core.enums.sort.UserSearchConfigSortField;
import org.twins.core.enums.sort.UserSearchPredicateSortField;
import org.twins.core.enums.sort.WorklogSearchConfigSortField;
import org.twins.core.enums.sort.WorklogSearchPredicateSortField;
import org.twins.core.service.comment.CommentSearchConfigDuplicateService;
import org.twins.core.service.comment.CommentSearchConfigExportService;
import org.twins.core.service.comment.CommentSearchConfigSearchService;
import org.twins.core.service.comment.CommentSearchConfigService;
import org.twins.core.service.comment.CommentSearchPredicateDuplicateService;
import org.twins.core.service.comment.CommentSearchPredicateExportService;
import org.twins.core.service.comment.CommentSearchPredicateSearchService;
import org.twins.core.service.comment.CommentSearchPredicateService;
import org.twins.core.service.datalist.DataListOptionSearchConfigDuplicateService;
import org.twins.core.service.datalist.DataListOptionSearchConfigExportService;
import org.twins.core.service.datalist.DataListOptionSearchConfigSearchService;
import org.twins.core.service.datalist.DataListOptionSearchConfigService;
import org.twins.core.service.datalist.DataListOptionSearchPredicateDuplicateService;
import org.twins.core.service.datalist.DataListOptionSearchPredicateExportService;
import org.twins.core.service.datalist.DataListOptionSearchPredicateSearchService;
import org.twins.core.service.datalist.DataListOptionSearchPredicateService;
import org.twins.core.service.twinclass.TwinClassSearchConfigDuplicateService;
import org.twins.core.service.twinclass.TwinClassSearchConfigExportService;
import org.twins.core.service.twinclass.TwinClassSearchConfigSearchService;
import org.twins.core.service.twinclass.TwinClassSearchConfigService;
import org.twins.core.service.twinclass.TwinClassSearchPredicateDuplicateService;
import org.twins.core.service.twinclass.TwinClassSearchPredicateExportService;
import org.twins.core.service.twinclass.TwinClassSearchPredicateSearchService;
import org.twins.core.service.twinclass.TwinClassSearchPredicateService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigDuplicateService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigExportService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigSearchService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchConfigService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateDuplicateService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateExportService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateSearchService;
import org.twins.core.service.twinclassfield.TwinClassFieldSearchPredicateService;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigDuplicateService;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigExportService;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigSearchService;
import org.twins.core.service.twinstatus.TwinStatusSearchConfigService;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateDuplicateService;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateExportService;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateSearchService;
import org.twins.core.service.twinstatus.TwinStatusSearchPredicateService;
import org.twins.core.service.user.UserSearchConfigDuplicateService;
import org.twins.core.service.user.UserSearchConfigExportService;
import org.twins.core.service.user.UserSearchConfigSearchService;
import org.twins.core.service.user.UserSearchConfigService;
import org.twins.core.service.user.UserSearchPredicateDuplicateService;
import org.twins.core.service.user.UserSearchPredicateExportService;
import org.twins.core.service.user.UserSearchPredicateSearchService;
import org.twins.core.service.user.UserSearchPredicateService;
import org.twins.core.service.worklog.WorklogSearchConfigDuplicateService;
import org.twins.core.service.worklog.WorklogSearchConfigExportService;
import org.twins.core.service.worklog.WorklogSearchConfigSearchService;
import org.twins.core.service.worklog.WorklogSearchConfigService;
import org.twins.core.service.worklog.WorklogSearchPredicateDuplicateService;
import org.twins.core.service.worklog.WorklogSearchPredicateExportService;
import org.twins.core.service.worklog.WorklogSearchPredicateSearchService;
import org.twins.core.service.worklog.WorklogSearchPredicateService;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Create / view / update / search / count / duplicate / export / delete of every configured-search table
 * (headers, predicates, twin search sorts and aliases) against a real postgres, plus the two access rules
 * the services add on top: system rows (domain_id IS NULL) are readable but never editable, and rows of
 * another domain are invisible.
 */
@Transactional
public class SearchConfigCrudIntegrationTest extends BaseIntegrationTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private DomainRepository domainRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private IdentityProviderRepository identityProviderRepository;
    @Autowired
    private PermissionSchemaRepository permissionSchemaRepository;
    @Autowired
    private TwinflowSchemaRepository twinflowSchemaRepository;
    @Autowired
    private TwinClassSchemaRepository twinClassSchemaRepository;
    @Autowired
    private TwinClassRepository twinClassRepository;

    @Autowired
    private TwinSearchConfigService twinSearchConfigService;
    @Autowired
    private TwinSearchPredicateService twinSearchPredicateService;
    @Autowired
    private TwinSearchSortService twinSearchSortService;
    @Autowired
    private TwinSearchAliasService twinSearchAliasService;
    @Autowired
    private TwinSearchConfigSearchService twinSearchConfigSearchService;
    @Autowired
    private TwinSearchPredicateSearchService twinSearchPredicateSearchService;
    @Autowired
    private TwinSearchSortSearchService twinSearchSortSearchService;
    @Autowired
    private TwinSearchAliasSearchService twinSearchAliasSearchService;
    @Autowired
    private TwinSearchConfigDuplicateService twinSearchConfigDuplicateService;
    @Autowired
    private TwinSearchAliasDuplicateService twinSearchAliasDuplicateService;
    @Autowired
    private TwinSearchConfigExportService twinSearchConfigExportService;
    @Autowired
    private TwinClassSearchConfigSearchService twinClassSearchConfigSearchService;
    @Autowired
    private TwinClassSearchConfigDuplicateService twinClassSearchConfigDuplicateService;
    @Autowired
    private TwinClassSearchConfigExportService twinClassSearchConfigExportService;
    @Autowired
    private TwinClassSearchPredicateSearchService twinClassSearchPredicateSearchService;
    @Autowired
    private TwinClassSearchPredicateDuplicateService twinClassSearchPredicateDuplicateService;
    @Autowired
    private TwinClassSearchPredicateExportService twinClassSearchPredicateExportService;
    @Autowired
    private TwinClassSearchConfigService twinClassSearchConfigService;
    @Autowired
    private TwinClassSearchPredicateService twinClassSearchPredicateService;
    @Autowired
    private TwinClassFieldSearchConfigSearchService twinClassFieldSearchConfigSearchService;
    @Autowired
    private TwinClassFieldSearchConfigDuplicateService twinClassFieldSearchConfigDuplicateService;
    @Autowired
    private TwinClassFieldSearchConfigExportService twinClassFieldSearchConfigExportService;
    @Autowired
    private TwinClassFieldSearchPredicateSearchService twinClassFieldSearchPredicateSearchService;
    @Autowired
    private TwinClassFieldSearchPredicateDuplicateService twinClassFieldSearchPredicateDuplicateService;
    @Autowired
    private TwinClassFieldSearchPredicateExportService twinClassFieldSearchPredicateExportService;
    @Autowired
    private TwinClassFieldSearchConfigService twinClassFieldSearchConfigService;
    @Autowired
    private TwinClassFieldSearchPredicateService twinClassFieldSearchPredicateService;
    @Autowired
    private UserSearchConfigSearchService userSearchConfigSearchService;
    @Autowired
    private UserSearchConfigDuplicateService userSearchConfigDuplicateService;
    @Autowired
    private UserSearchConfigExportService userSearchConfigExportService;
    @Autowired
    private UserSearchPredicateSearchService userSearchPredicateSearchService;
    @Autowired
    private UserSearchPredicateDuplicateService userSearchPredicateDuplicateService;
    @Autowired
    private UserSearchPredicateExportService userSearchPredicateExportService;
    @Autowired
    private UserSearchConfigService userSearchConfigService;
    @Autowired
    private UserSearchPredicateService userSearchPredicateService;
    @Autowired
    private DataListOptionSearchConfigSearchService dataListOptionSearchConfigSearchService;
    @Autowired
    private DataListOptionSearchConfigDuplicateService dataListOptionSearchConfigDuplicateService;
    @Autowired
    private DataListOptionSearchConfigExportService dataListOptionSearchConfigExportService;
    @Autowired
    private DataListOptionSearchPredicateSearchService dataListOptionSearchPredicateSearchService;
    @Autowired
    private DataListOptionSearchPredicateDuplicateService dataListOptionSearchPredicateDuplicateService;
    @Autowired
    private DataListOptionSearchPredicateExportService dataListOptionSearchPredicateExportService;
    @Autowired
    private DataListOptionSearchConfigService dataListOptionSearchConfigService;
    @Autowired
    private DataListOptionSearchPredicateService dataListOptionSearchPredicateService;
    @Autowired
    private CommentSearchConfigSearchService commentSearchConfigSearchService;
    @Autowired
    private CommentSearchConfigDuplicateService commentSearchConfigDuplicateService;
    @Autowired
    private CommentSearchConfigExportService commentSearchConfigExportService;
    @Autowired
    private CommentSearchPredicateSearchService commentSearchPredicateSearchService;
    @Autowired
    private CommentSearchPredicateDuplicateService commentSearchPredicateDuplicateService;
    @Autowired
    private CommentSearchPredicateExportService commentSearchPredicateExportService;
    @Autowired
    private CommentSearchConfigService commentSearchConfigService;
    @Autowired
    private CommentSearchPredicateService commentSearchPredicateService;
    @Autowired
    private TwinStatusSearchConfigSearchService twinStatusSearchConfigSearchService;
    @Autowired
    private TwinStatusSearchConfigDuplicateService twinStatusSearchConfigDuplicateService;
    @Autowired
    private TwinStatusSearchConfigExportService twinStatusSearchConfigExportService;
    @Autowired
    private TwinStatusSearchPredicateSearchService twinStatusSearchPredicateSearchService;
    @Autowired
    private TwinStatusSearchPredicateDuplicateService twinStatusSearchPredicateDuplicateService;
    @Autowired
    private TwinStatusSearchPredicateExportService twinStatusSearchPredicateExportService;
    @Autowired
    private TwinStatusSearchConfigService twinStatusSearchConfigService;
    @Autowired
    private TwinStatusSearchPredicateService twinStatusSearchPredicateService;
    @Autowired
    private WorklogSearchConfigSearchService worklogSearchConfigSearchService;
    @Autowired
    private WorklogSearchConfigDuplicateService worklogSearchConfigDuplicateService;
    @Autowired
    private WorklogSearchConfigExportService worklogSearchConfigExportService;
    @Autowired
    private WorklogSearchPredicateSearchService worklogSearchPredicateSearchService;
    @Autowired
    private WorklogSearchPredicateDuplicateService worklogSearchPredicateDuplicateService;
    @Autowired
    private WorklogSearchPredicateExportService worklogSearchPredicateExportService;
    @Autowired
    private WorklogSearchConfigService worklogSearchConfigService;
    @Autowired
    private WorklogSearchPredicateService worklogSearchPredicateService;

    @MockitoBean
    private AuthService authService;

    private UUID domainId;
    private UUID userId;
    private UUID idpId;
    private UUID ancestorTwinClassId;

    private static final UUID PERMISSION_SCHEMA_ID = UUID.fromString("00000000-0000-0000-0012-000000000001");
    private static final UUID TWINFLOW_SCHEMA_ID = UUID.fromString("00000000-0000-0000-0013-000000000001");
    private static final UUID TWIN_CLASS_SCHEMA_ID = UUID.fromString("00000000-0000-0000-0014-000000000001");

    @BeforeEach
    public void setupData() throws ServiceException {
        userId = UUID.randomUUID();
        userRepository.save(new UserEntity()
                .setId(userId)
                .setName("Test User")
                .setEmail("test_" + userId + "@example.com")
                .setUserStatusId(UserStatus.ACTIVE));
        idpId = UUID.randomUUID();
        identityProviderRepository.save(new IdentityProviderEntity()
                .setId(idpId)
                .setName("Test IDP")
                .setStatus(IdentityProviderEntity.IdentityProviderStatus.ACTIVE)
                .setTrustorFeaturerId(3501));
        permissionSchemaRepository.save(new PermissionSchemaEntity().setId(PERMISSION_SCHEMA_ID).setCreatedByUserId(userId).setName("System Perm"));
        twinflowSchemaRepository.save(new TwinflowSchemaEntity().setId(TWINFLOW_SCHEMA_ID).setCreatedByUserId(userId).setName("System Flow"));
        twinClassSchemaRepository.save(new TwinClassSchemaEntity().setId(TWIN_CLASS_SCHEMA_ID).setCreatedByUserId(userId).setName("System Class Schema"));
        ancestorTwinClassId = UUID.randomUUID();
        twinClassRepository.save(new TwinClassEntity()
                .setId(ancestorTwinClassId)
                .setDomainId(null)
                .setKey("TEST_SEARCH_CONFIG_CLASS")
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
                .setAliasSpace(false));
        entityManager.flush();
        domainId = createDomain();

        ApiUser apiUser = Mockito.mock(ApiUser.class);
        Mockito.when(apiUser.getDomainId()).thenReturn(domainId);
        Mockito.when(apiUser.getDomain()).thenReturn(new DomainEntity().setId(domainId));
        Mockito.when(apiUser.getUserId()).thenReturn(userId);
        Mockito.when(apiUser.getLocale()).thenReturn(Locale.ENGLISH);
        Mockito.when(authService.getApiUser()).thenReturn(apiUser);
    }

    private UUID createDomain() {
        UUID id = UUID.randomUUID();
        domainRepository.save(new DomainEntity()
                .setId(id)
                .setKey("TEST_SEARCH_CONFIG_DOMAIN_" + id)
                .setName("Test Domain")
                .setDomainType(DomainType.basic)
                .setDomainStatusId(DomainStatus.ACTIVE)
                .setIdentityProviderId(idpId)
                .setPermissionSchemaId(PERMISSION_SCHEMA_ID)
                .setTwinflowSchemaId(TWINFLOW_SCHEMA_ID)
                .setTwinClassSchemaId(TWIN_CLASS_SCHEMA_ID)
                .setAncestorTwinClassId(ancestorTwinClassId)
                .setAttachmentsStorageUsedCount(0L)
                .setAttachmentsStorageUsedSize(0L)
                .setDomainUserInitiatorFeaturerId(3401)
                .setBusinessAccountInitiatorFeaturerId(3401));
        entityManager.flush();
        return id;
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private int countRows(String sql, Object... args) {
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, args);
        return count != null ? count : 0;
    }

    @Test
    public void twinClassSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        TwinClassSearchConfigCreate create = new TwinClassSearchConfigCreate();
        create.setTwinClassSearchConfig(new TwinClassSearchEntity().setName("cfg").setClassSorterFeaturerId(5801));
        TwinClassSearchEntity header = twinClassSearchConfigService.createTwinClassSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        TwinClassSearchPredicateCreate predicateCreate = new TwinClassSearchPredicateCreate();
        predicateCreate.setTwinClassSearchPredicate(new TwinClassSearchPredicateEntity().setTwinClassSearchId(header.getId()).setClassFinderFeaturerId(3903).setClassFinderParams(new HashMap<>(Map.of("excludeAbstract", "true"))));
        TwinClassSearchPredicateEntity predicate = twinClassSearchPredicateService.createTwinClassSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", twinClassSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), twinClassSearchPredicateService.findEntitySafe(predicate.getId()).getTwinClassSearchId());

        // update: null fields stay untouched
        TwinClassSearchConfigUpdate update = new TwinClassSearchConfigUpdate();
        update.setTwinClassSearchConfig(new TwinClassSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        twinClassSearchConfigService.updateTwinClassSearchConfigs(List.of(update));
        flushAndClear();
        TwinClassSearchEntity updated = twinClassSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(5801, updated.getClassSorterFeaturerId());
        TwinClassSearchPredicateUpdate predicateUpdate = new TwinClassSearchPredicateUpdate();
        predicateUpdate.setTwinClassSearchPredicate(new TwinClassSearchPredicateEntity().setId(predicate.getId()).setClassFinderFeaturerId(3903).setClassFinderParams(new HashMap<>(Map.of("excludeAbstract", "true"))));
        assertEquals(1, twinClassSearchPredicateService.updateTwinClassSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        TwinClassSearchConfigSearch search = new TwinClassSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(5801))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (TwinClassSearchConfigSortField sortField : TwinClassSearchConfigSortField.values())
            assertEquals(1, twinClassSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, twinClassSearchConfigSearchService.count(search));
        TwinClassSearchPredicateSearch predicateSearch = new TwinClassSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(3903))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (TwinClassSearchPredicateSortField sortField : TwinClassSearchPredicateSortField.values())
            assertEquals(1, twinClassSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, twinClassSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        TwinClassSearchConfigDuplicate duplicate = new TwinClassSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        TwinClassSearchEntity copy = twinClassSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from twin_class_search_predicate where twin_class_search_id = ?", copy.getId()));
        TwinClassSearchPredicateDuplicate predicateDuplicate = new TwinClassSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        TwinClassSearchPredicateEntity predicateCopy = twinClassSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getTwinClassSearchId());
        assertEquals(2, countRows("select count(*) from twin_class_search_predicate where twin_class_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = twinClassSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("twin_class_search") < sql.indexOf("twin_class_search_predicate"));
        assertFalse(twinClassSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(twinClassSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        twinClassSearchPredicateService.deleteTwinClassSearchPredicates(Set.of(predicateCopy.getId()));
        twinClassSearchConfigService.deleteTwinClassSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_class_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_class_search_predicate where twin_class_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from twin_class_search where id = ?", copy.getId()));
    }

    @Test
    public void twinClassFieldSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        TwinClassFieldSearchConfigCreate create = new TwinClassFieldSearchConfigCreate();
        create.setTwinClassFieldSearchConfig(new TwinClassFieldSearchEntity().setName("cfg").setFieldSorterFeaturerId(4001));
        TwinClassFieldSearchEntity header = twinClassFieldSearchConfigService.createTwinClassFieldSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        TwinClassFieldSearchPredicateCreate predicateCreate = new TwinClassFieldSearchPredicateCreate();
        predicateCreate.setTwinClassFieldSearchPredicate(new TwinClassFieldSearchPredicateEntity().setTwinClassFieldSearchId(header.getId()).setFieldFinderFeaturerId(3203).setFieldFinderParams(new HashMap<>(Map.of())));
        TwinClassFieldSearchPredicateEntity predicate = twinClassFieldSearchPredicateService.createTwinClassFieldSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", twinClassFieldSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), twinClassFieldSearchPredicateService.findEntitySafe(predicate.getId()).getTwinClassFieldSearchId());

        // update: null fields stay untouched
        TwinClassFieldSearchConfigUpdate update = new TwinClassFieldSearchConfigUpdate();
        update.setTwinClassFieldSearchConfig(new TwinClassFieldSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        twinClassFieldSearchConfigService.updateTwinClassFieldSearchConfigs(List.of(update));
        flushAndClear();
        TwinClassFieldSearchEntity updated = twinClassFieldSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(4001, updated.getFieldSorterFeaturerId());
        TwinClassFieldSearchPredicateUpdate predicateUpdate = new TwinClassFieldSearchPredicateUpdate();
        predicateUpdate.setTwinClassFieldSearchPredicate(new TwinClassFieldSearchPredicateEntity().setId(predicate.getId()).setFieldFinderFeaturerId(3203).setFieldFinderParams(new HashMap<>(Map.of())));
        assertEquals(1, twinClassFieldSearchPredicateService.updateTwinClassFieldSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        TwinClassFieldSearchConfigSearch search = new TwinClassFieldSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(4001))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (TwinClassFieldSearchConfigSortField sortField : TwinClassFieldSearchConfigSortField.values())
            assertEquals(1, twinClassFieldSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, twinClassFieldSearchConfigSearchService.count(search));
        TwinClassFieldSearchPredicateSearch predicateSearch = new TwinClassFieldSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(3203))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (TwinClassFieldSearchPredicateSortField sortField : TwinClassFieldSearchPredicateSortField.values())
            assertEquals(1, twinClassFieldSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, twinClassFieldSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        TwinClassFieldSearchConfigDuplicate duplicate = new TwinClassFieldSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        TwinClassFieldSearchEntity copy = twinClassFieldSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from twin_class_field_search_predicate where twin_class_field_search_id = ?", copy.getId()));
        TwinClassFieldSearchPredicateDuplicate predicateDuplicate = new TwinClassFieldSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        TwinClassFieldSearchPredicateEntity predicateCopy = twinClassFieldSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getTwinClassFieldSearchId());
        assertEquals(2, countRows("select count(*) from twin_class_field_search_predicate where twin_class_field_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = twinClassFieldSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("twin_class_field_search") < sql.indexOf("twin_class_field_search_predicate"));
        assertFalse(twinClassFieldSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(twinClassFieldSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        twinClassFieldSearchPredicateService.deleteTwinClassFieldSearchPredicates(Set.of(predicateCopy.getId()));
        twinClassFieldSearchConfigService.deleteTwinClassFieldSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_class_field_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_class_field_search_predicate where twin_class_field_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from twin_class_field_search where id = ?", copy.getId()));
    }

    @Test
    public void userSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        UserSearchConfigCreate create = new UserSearchConfigCreate();
        create.setUserSearchConfig(new UserSearchEntity().setName("cfg").setUserSorterFeaturerId(4201));
        UserSearchEntity header = userSearchConfigService.createUserSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        UserSearchPredicateCreate predicateCreate = new UserSearchPredicateCreate();
        predicateCreate.setUserSearchPredicate(new UserSearchPredicateEntity().setUserSearchId(header.getId()).setUserFinderFeaturerId(4301).setUserFinderParams(new HashMap<>(Map.of("roleId", UUID.randomUUID().toString(), "exclude", "false"))));
        UserSearchPredicateEntity predicate = userSearchPredicateService.createUserSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", userSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), userSearchPredicateService.findEntitySafe(predicate.getId()).getUserSearchId());

        // update: null fields stay untouched
        UserSearchConfigUpdate update = new UserSearchConfigUpdate();
        update.setUserSearchConfig(new UserSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        userSearchConfigService.updateUserSearchConfigs(List.of(update));
        flushAndClear();
        UserSearchEntity updated = userSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(4201, updated.getUserSorterFeaturerId());
        UserSearchPredicateUpdate predicateUpdate = new UserSearchPredicateUpdate();
        predicateUpdate.setUserSearchPredicate(new UserSearchPredicateEntity().setId(predicate.getId()).setUserFinderFeaturerId(4301).setUserFinderParams(new HashMap<>(Map.of("roleId", UUID.randomUUID().toString(), "exclude", "false"))));
        assertEquals(1, userSearchPredicateService.updateUserSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        UserSearchConfigSearch search = new UserSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(4201))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (UserSearchConfigSortField sortField : UserSearchConfigSortField.values())
            assertEquals(1, userSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, userSearchConfigSearchService.count(search));
        UserSearchPredicateSearch predicateSearch = new UserSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(4301))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (UserSearchPredicateSortField sortField : UserSearchPredicateSortField.values())
            assertEquals(1, userSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, userSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        UserSearchConfigDuplicate duplicate = new UserSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        UserSearchEntity copy = userSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from user_search_predicate where user_search_id = ?", copy.getId()));
        UserSearchPredicateDuplicate predicateDuplicate = new UserSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        UserSearchPredicateEntity predicateCopy = userSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getUserSearchId());
        assertEquals(2, countRows("select count(*) from user_search_predicate where user_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = userSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("user_search") < sql.indexOf("user_search_predicate"));
        assertFalse(userSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(userSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        userSearchPredicateService.deleteUserSearchPredicates(Set.of(predicateCopy.getId()));
        userSearchConfigService.deleteUserSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from user_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from user_search_predicate where user_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from user_search where id = ?", copy.getId()));
    }

    @Test
    public void dataListOptionSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        DataListOptionSearchConfigCreate create = new DataListOptionSearchConfigCreate();
        create.setDataListOptionSearchConfig(new DataListOptionSearchEntity().setName("cfg").setOptionSorterFeaturerId(5201));
        DataListOptionSearchEntity header = dataListOptionSearchConfigService.createDataListOptionSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        DataListOptionSearchPredicateCreate predicateCreate = new DataListOptionSearchPredicateCreate();
        predicateCreate.setDataListOptionSearchPredicate(new DataListOptionSearchPredicateEntity().setDataListOptionSearchId(header.getId()).setOptionFinderFeaturerId(5101).setOptionFinderParams(new HashMap<>(Map.of())));
        DataListOptionSearchPredicateEntity predicate = dataListOptionSearchPredicateService.createDataListOptionSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", dataListOptionSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), dataListOptionSearchPredicateService.findEntitySafe(predicate.getId()).getDataListOptionSearchId());

        // update: null fields stay untouched
        DataListOptionSearchConfigUpdate update = new DataListOptionSearchConfigUpdate();
        update.setDataListOptionSearchConfig(new DataListOptionSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        dataListOptionSearchConfigService.updateDataListOptionSearchConfigs(List.of(update));
        flushAndClear();
        DataListOptionSearchEntity updated = dataListOptionSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(5201, updated.getOptionSorterFeaturerId());
        DataListOptionSearchPredicateUpdate predicateUpdate = new DataListOptionSearchPredicateUpdate();
        predicateUpdate.setDataListOptionSearchPredicate(new DataListOptionSearchPredicateEntity().setId(predicate.getId()).setOptionFinderFeaturerId(5101).setOptionFinderParams(new HashMap<>(Map.of())));
        assertEquals(1, dataListOptionSearchPredicateService.updateDataListOptionSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        DataListOptionSearchConfigSearch search = new DataListOptionSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(5201))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (DataListOptionSearchConfigSortField sortField : DataListOptionSearchConfigSortField.values())
            assertEquals(1, dataListOptionSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, dataListOptionSearchConfigSearchService.count(search));
        DataListOptionSearchPredicateSearch predicateSearch = new DataListOptionSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(5101))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (DataListOptionSearchPredicateSortField sortField : DataListOptionSearchPredicateSortField.values())
            assertEquals(1, dataListOptionSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, dataListOptionSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        DataListOptionSearchConfigDuplicate duplicate = new DataListOptionSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        DataListOptionSearchEntity copy = dataListOptionSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from data_list_option_search_predicate where data_list_option_search_id = ?", copy.getId()));
        DataListOptionSearchPredicateDuplicate predicateDuplicate = new DataListOptionSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        DataListOptionSearchPredicateEntity predicateCopy = dataListOptionSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getDataListOptionSearchId());
        assertEquals(2, countRows("select count(*) from data_list_option_search_predicate where data_list_option_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = dataListOptionSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("data_list_option_search") < sql.indexOf("data_list_option_search_predicate"));
        assertFalse(dataListOptionSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(dataListOptionSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        dataListOptionSearchPredicateService.deleteDataListOptionSearchPredicates(Set.of(predicateCopy.getId()));
        dataListOptionSearchConfigService.deleteDataListOptionSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from data_list_option_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from data_list_option_search_predicate where data_list_option_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from data_list_option_search where id = ?", copy.getId()));
    }

    @Test
    public void commentSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        CommentSearchConfigCreate create = new CommentSearchConfigCreate();
        create.setCommentSearchConfig(new TwinCommentSearchEntity().setName("cfg").setCommentSorterFeaturerId(6001));
        TwinCommentSearchEntity header = commentSearchConfigService.createCommentSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        CommentSearchPredicateCreate predicateCreate = new CommentSearchPredicateCreate();
        predicateCreate.setCommentSearchPredicate(new TwinCommentSearchPredicateEntity().setTwinCommentSearchId(header.getId()).setCommentFinderFeaturerId(5901).setCommentFinderParams(new HashMap<>(Map.of())));
        TwinCommentSearchPredicateEntity predicate = commentSearchPredicateService.createCommentSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", commentSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), commentSearchPredicateService.findEntitySafe(predicate.getId()).getTwinCommentSearchId());

        // update: null fields stay untouched
        CommentSearchConfigUpdate update = new CommentSearchConfigUpdate();
        update.setCommentSearchConfig(new TwinCommentSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        commentSearchConfigService.updateCommentSearchConfigs(List.of(update));
        flushAndClear();
        TwinCommentSearchEntity updated = commentSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(6001, updated.getCommentSorterFeaturerId());
        CommentSearchPredicateUpdate predicateUpdate = new CommentSearchPredicateUpdate();
        predicateUpdate.setCommentSearchPredicate(new TwinCommentSearchPredicateEntity().setId(predicate.getId()).setCommentFinderFeaturerId(5901).setCommentFinderParams(new HashMap<>(Map.of())));
        assertEquals(1, commentSearchPredicateService.updateCommentSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        CommentSearchConfigSearch search = new CommentSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(6001))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (CommentSearchConfigSortField sortField : CommentSearchConfigSortField.values())
            assertEquals(1, commentSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, commentSearchConfigSearchService.count(search));
        CommentSearchPredicateSearch predicateSearch = new CommentSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(5901))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (CommentSearchPredicateSortField sortField : CommentSearchPredicateSortField.values())
            assertEquals(1, commentSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, commentSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        CommentSearchConfigDuplicate duplicate = new CommentSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        TwinCommentSearchEntity copy = commentSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from twin_comment_search_predicate where twin_comment_search_id = ?", copy.getId()));
        CommentSearchPredicateDuplicate predicateDuplicate = new CommentSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        TwinCommentSearchPredicateEntity predicateCopy = commentSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getTwinCommentSearchId());
        assertEquals(2, countRows("select count(*) from twin_comment_search_predicate where twin_comment_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = commentSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("twin_comment_search") < sql.indexOf("twin_comment_search_predicate"));
        assertFalse(commentSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(commentSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        commentSearchPredicateService.deleteCommentSearchPredicates(Set.of(predicateCopy.getId()));
        commentSearchConfigService.deleteCommentSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_comment_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_comment_search_predicate where twin_comment_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from twin_comment_search where id = ?", copy.getId()));
    }

    @Test
    public void twinStatusSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        TwinStatusSearchConfigCreate create = new TwinStatusSearchConfigCreate();
        create.setTwinStatusSearchConfig(new TwinStatusSearchEntity().setName("cfg").setStatusSorterFeaturerId(6201));
        TwinStatusSearchEntity header = twinStatusSearchConfigService.createTwinStatusSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        TwinStatusSearchPredicateCreate predicateCreate = new TwinStatusSearchPredicateCreate();
        predicateCreate.setTwinStatusSearchPredicate(new TwinStatusSearchPredicateEntity().setTwinStatusSearchId(header.getId()).setStatusFinderFeaturerId(6101).setStatusFinderParams(new HashMap<>(Map.of())));
        TwinStatusSearchPredicateEntity predicate = twinStatusSearchPredicateService.createTwinStatusSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", twinStatusSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), twinStatusSearchPredicateService.findEntitySafe(predicate.getId()).getTwinStatusSearchId());

        // update: null fields stay untouched
        TwinStatusSearchConfigUpdate update = new TwinStatusSearchConfigUpdate();
        update.setTwinStatusSearchConfig(new TwinStatusSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        twinStatusSearchConfigService.updateTwinStatusSearchConfigs(List.of(update));
        flushAndClear();
        TwinStatusSearchEntity updated = twinStatusSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(6201, updated.getStatusSorterFeaturerId());
        TwinStatusSearchPredicateUpdate predicateUpdate = new TwinStatusSearchPredicateUpdate();
        predicateUpdate.setTwinStatusSearchPredicate(new TwinStatusSearchPredicateEntity().setId(predicate.getId()).setStatusFinderFeaturerId(6101).setStatusFinderParams(new HashMap<>(Map.of())));
        assertEquals(1, twinStatusSearchPredicateService.updateTwinStatusSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        TwinStatusSearchConfigSearch search = new TwinStatusSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(6201))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (TwinStatusSearchConfigSortField sortField : TwinStatusSearchConfigSortField.values())
            assertEquals(1, twinStatusSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, twinStatusSearchConfigSearchService.count(search));
        TwinStatusSearchPredicateSearch predicateSearch = new TwinStatusSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(6101))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (TwinStatusSearchPredicateSortField sortField : TwinStatusSearchPredicateSortField.values())
            assertEquals(1, twinStatusSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, twinStatusSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        TwinStatusSearchConfigDuplicate duplicate = new TwinStatusSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        TwinStatusSearchEntity copy = twinStatusSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from twin_status_search_predicate where twin_status_search_id = ?", copy.getId()));
        TwinStatusSearchPredicateDuplicate predicateDuplicate = new TwinStatusSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        TwinStatusSearchPredicateEntity predicateCopy = twinStatusSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getTwinStatusSearchId());
        assertEquals(2, countRows("select count(*) from twin_status_search_predicate where twin_status_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = twinStatusSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("twin_status_search") < sql.indexOf("twin_status_search_predicate"));
        assertFalse(twinStatusSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(twinStatusSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        twinStatusSearchPredicateService.deleteTwinStatusSearchPredicates(Set.of(predicateCopy.getId()));
        twinStatusSearchConfigService.deleteTwinStatusSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_status_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_status_search_predicate where twin_status_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from twin_status_search where id = ?", copy.getId()));
    }

    @Test
    public void worklogSearchConfigLifecycle() throws Exception {
        // create: header lands in the current domain, featurer params are normalized
        WorklogSearchConfigCreate create = new WorklogSearchConfigCreate();
        create.setWorklogSearchConfig(new WorklogSearchEntity().setName("cfg").setWorklogSorterFeaturerId(1401));
        WorklogSearchEntity header = worklogSearchConfigService.createWorklogSearchConfigs(List.of(create)).getFirst();
        assertNotNull(header.getId());
        assertEquals(domainId, header.getDomainId());
        assertEquals(Boolean.FALSE, header.getForceSorting());
        WorklogSearchPredicateCreate predicateCreate = new WorklogSearchPredicateCreate();
        predicateCreate.setWorklogSearchPredicate(new WorklogSearchPredicateEntity().setWorklogSearchId(header.getId()).setWorklogFinderFeaturerId(1201).setWorklogFinderParams(new HashMap<>(Map.of())));
        WorklogSearchPredicateEntity predicate = worklogSearchPredicateService.createWorklogSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();

        // view
        assertEquals("cfg", worklogSearchConfigService.findEntitySafe(header.getId()).getName());
        assertEquals(header.getId(), worklogSearchPredicateService.findEntitySafe(predicate.getId()).getWorklogSearchId());

        // update: null fields stay untouched
        WorklogSearchConfigUpdate update = new WorklogSearchConfigUpdate();
        update.setWorklogSearchConfig(new WorklogSearchEntity().setId(header.getId()).setName("cfg2").setForceSorting(true));
        worklogSearchConfigService.updateWorklogSearchConfigs(List.of(update));
        flushAndClear();
        WorklogSearchEntity updated = worklogSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals(Boolean.TRUE, updated.getForceSorting());
        assertEquals(1401, updated.getWorklogSorterFeaturerId());
        WorklogSearchPredicateUpdate predicateUpdate = new WorklogSearchPredicateUpdate();
        predicateUpdate.setWorklogSearchPredicate(new WorklogSearchPredicateEntity().setId(predicate.getId()).setWorklogFinderFeaturerId(1201).setWorklogFinderParams(new HashMap<>(Map.of())));
        assertEquals(1, worklogSearchPredicateService.updateWorklogSearchPredicates(List.of(predicateUpdate)).size());
        flushAndClear();

        // search + count, every sort field
        WorklogSearchConfigSearch search = new WorklogSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setNameLikeList(Set.of("cfg2"))
                .setNameNotLikeList(Set.of("zzz"))
                .setSorterFeaturerIdList(Set.of(1401))
                .setSorterFeaturerIdExcludeList(Set.of(-1))
                .setForceSorting(Ternary.ONLY);
        for (WorklogSearchConfigSortField sortField : WorklogSearchConfigSortField.values())
            assertEquals(1, worklogSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, worklogSearchConfigSearchService.count(search));
        WorklogSearchPredicateSearch predicateSearch = new WorklogSearchPredicateSearch()
                .setIdList(Set.of(predicate.getId()))
                .setIdExcludeList(Set.of(UUID.randomUUID()))
                .setSearchIdList(Set.of(header.getId()))
                .setSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setFinderFeaturerIdList(Set.of(1201))
                .setFinderFeaturerIdExcludeList(Set.of(-1));
        for (WorklogSearchPredicateSortField sortField : WorklogSearchPredicateSortField.values())
            assertEquals(1, worklogSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, worklogSearchPredicateSearchService.count(predicateSearch));

        // duplicate: header with predicates, then a predicate in place
        WorklogSearchConfigDuplicate duplicate = new WorklogSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        duplicate.setNewName("copy");
        WorklogSearchEntity copy = worklogSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertNotEquals(header.getId(), copy.getId());
        assertEquals("copy", copy.getName());
        assertEquals(1, countRows("select count(*) from worklog_search_predicate where worklog_search_id = ?", copy.getId()));
        WorklogSearchPredicateDuplicate predicateDuplicate = new WorklogSearchPredicateDuplicate();
        predicateDuplicate.setOriginalEntityId(predicate.getId());
        WorklogSearchPredicateEntity predicateCopy = worklogSearchPredicateDuplicateService.duplicate(predicateDuplicate);
        flushAndClear();
        assertEquals(header.getId(), predicateCopy.getWorklogSearchId());
        assertEquals(2, countRows("select count(*) from worklog_search_predicate where worklog_search_id = ?", header.getId()));

        // export: header first, then predicates
        String sql = worklogSearchConfigExportService.exportToSql(Set.of(header.getId()), true);
        assertTrue(sql.contains(header.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("worklog_search") < sql.indexOf("worklog_search_predicate"));
        assertFalse(worklogSearchConfigExportService.exportToSql(Set.of(header.getId()), false).contains(predicate.getId().toString()));
        assertTrue(worklogSearchPredicateExportService.exportToSql(Set.of(predicate.getId())).contains(predicate.getId().toString()));

        // delete: a predicate, then the header together with the remaining predicates
        worklogSearchPredicateService.deleteWorklogSearchPredicates(Set.of(predicateCopy.getId()));
        worklogSearchConfigService.deleteWorklogSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from worklog_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from worklog_search_predicate where worklog_search_id = ?", header.getId()));
        assertEquals(1, countRows("select count(*) from worklog_search where id = ?", copy.getId()));
    }

    @Test
    public void twinSearchConfigLifecycle() throws Exception {
        // alias: lands in the current domain, the key is unique within it
        TwinSearchAliasCreate aliasCreate = new TwinSearchAliasCreate();
        aliasCreate.setTwinSearchAlias(new TwinSearchAliasEntity().setAlias("alias_one").setTwinSearchDetectorFeaturerId(2801));
        TwinSearchAliasEntity alias = twinSearchAliasService.createTwinSearchAliases(List.of(aliasCreate)).getFirst();
        assertEquals(domainId, alias.getDomainId());
        flushAndClear();
        TwinSearchAliasCreate sameAliasCreate = new TwinSearchAliasCreate();
        sameAliasCreate.setTwinSearchAlias(new TwinSearchAliasEntity().setAlias("alias_one").setTwinSearchDetectorFeaturerId(2801));
        ServiceException aliasTaken = assertThrows(ServiceException.class, () -> twinSearchAliasService.createTwinSearchAliases(List.of(sameAliasCreate)));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_ALIAS_ALREADY_IN_USE.getCode(), aliasTaken.getErrorCode());

        // header: the executor featurer defaults to "by predicates"
        TwinSearchConfigCreate create = new TwinSearchConfigCreate();
        create.setTwinSearchConfig(new TwinSearchEntity().setName("cfg").setTwinSearchAliasId(alias.getId()).setTwinSearchExecutorFeaturerId(null));
        TwinSearchEntity header = twinSearchConfigService.createTwinSearchConfigs(List.of(create)).getFirst();
        assertEquals(domainId, header.getDomainId());
        assertEquals(5701, header.getTwinSearchExecutorFeaturerId());
        assertNotNull(header.getCreatedAt());
        TwinSearchPredicateCreate predicateCreate = new TwinSearchPredicateCreate();
        predicateCreate.setTwinSearchPredicate(new TwinSearchPredicateEntity().setTwinSearchId(header.getId()).setDescription("mine")
                .setTwinFinderFeaturerId(2701).setTwinFinderParams(new HashMap<>(Map.of("exclude", "false"))));
        TwinSearchPredicateEntity predicate = twinSearchPredicateService.createTwinSearchPredicates(List.of(predicateCreate)).getFirst();
        flushAndClear();
        assertEquals(2701, twinSearchPredicateService.findEntitySafe(predicate.getId()).getTwinFinderFeaturerId());

        // sort rows need an existing twin class field
        List<UUID> twinClassFieldIds = jdbcTemplate.queryForList("select id from twin_class_field limit 1", UUID.class);
        TwinSearchSortEntity sort = null;
        if (!twinClassFieldIds.isEmpty()) {
            TwinSearchSortCreate sortCreate = new TwinSearchSortCreate();
            sortCreate.setTwinSearchSort(new TwinSearchSortEntity().setTwinSearchId(header.getId()).setOrder(1).setTwinClassFieldId(twinClassFieldIds.getFirst()));
            sort = twinSearchSortService.createTwinSearchSorts(List.of(sortCreate)).getFirst();
            assertEquals(org.hibernate.query.SortDirection.ASCENDING, sort.getDirection());
            flushAndClear();
            TwinSearchSortUpdate sortUpdate = new TwinSearchSortUpdate();
            sortUpdate.setTwinSearchSort(new TwinSearchSortEntity().setId(sort.getId()).setDirection(org.hibernate.query.SortDirection.DESCENDING));
            twinSearchSortService.updateTwinSearchSorts(List.of(sortUpdate));
            flushAndClear();
            assertEquals(org.hibernate.query.SortDirection.DESCENDING, twinSearchSortService.findEntitySafe(sort.getId()).getDirection());
            TwinSearchSortSearch sortSearch = new TwinSearchSortSearch()
                    .setSearchIdList(Set.of(header.getId()))
                    .setTwinClassFieldIdList(Set.of(twinClassFieldIds.getFirst()))
                    .setTwinClassFieldIdExcludeList(Set.of(UUID.randomUUID()));
            for (TwinSearchSortSortField sortField : TwinSearchSortSortField.values())
                assertEquals(1, twinSearchSortSearchService.search(sortSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        }

        // update
        TwinSearchConfigUpdate update = new TwinSearchConfigUpdate();
        update.setTwinSearchConfig(new TwinSearchEntity().setId(header.getId()).setName("cfg2").setDescription("described").setTwinSearchExecutorFeaturerId(null));
        twinSearchConfigService.updateTwinSearchConfigs(List.of(update));
        flushAndClear();
        TwinSearchEntity updated = twinSearchConfigService.findEntitySafe(header.getId());
        assertEquals("cfg2", updated.getName());
        assertEquals("described", updated.getDescription());
        assertEquals(alias.getId(), updated.getTwinSearchAliasId());
        assertEquals(5701, updated.getTwinSearchExecutorFeaturerId());

        // search + count, every sort field
        TwinSearchConfigSearch search = new TwinSearchConfigSearch()
                .setIdList(Set.of(header.getId()))
                .setNameLikeList(Set.of("cfg2"))
                .setDescriptionLikeList(Set.of("desc%"))
                .setDescriptionNotLikeList(Set.of("zzz"))
                .setTwinSearchAliasIdList(Set.of(alias.getId()))
                .setPermissionIdExcludeList(Set.of(UUID.randomUUID()))
                .setHeadTwinSearchIdExcludeList(Set.of(UUID.randomUUID()))
                .setTwinSearchExecutorFeaturerIdList(Set.of(5701))
                .setForceSorting(Ternary.ONLY_NOT);
        for (TwinSearchConfigSortField sortField : TwinSearchConfigSortField.values())
            assertEquals(1, twinSearchConfigSearchService.search(search, SimplePagination.FRIENDLY, sortField, SortDirection.DESC).getList().size());
        assertEquals(1L, twinSearchConfigSearchService.count(search));
        TwinSearchPredicateSearch predicateSearch = new TwinSearchPredicateSearch()
                .setSearchIdList(Set.of(header.getId()))
                .setDescriptionLikeList(Set.of("mine"))
                .setFinderFeaturerIdList(Set.of(2701));
        for (TwinSearchPredicateSortField sortField : TwinSearchPredicateSortField.values())
            assertEquals(1, twinSearchPredicateSearchService.search(predicateSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        TwinSearchAliasSearch aliasSearch = new TwinSearchAliasSearch()
                .setIdList(Set.of(alias.getId()))
                .setAliasLikeList(Set.of("alias_%"))
                .setTwinSearchDetectorFeaturerIdList(Set.of(2801));
        for (TwinSearchAliasSortField sortField : TwinSearchAliasSortField.values())
            assertEquals(1, twinSearchAliasSearchService.search(aliasSearch, SimplePagination.FRIENDLY, sortField, SortDirection.ASC).getList().size());
        assertEquals(1L, twinSearchAliasSearchService.count(aliasSearch));

        // duplicate: predicates and sorts follow the header, the alias reference deliberately does not
        TwinSearchConfigDuplicate duplicate = new TwinSearchConfigDuplicate();
        duplicate.setOriginalEntityId(header.getId());
        TwinSearchEntity copy = twinSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertEquals("cfg2", copy.getName());
        assertNull(copy.getTwinSearchAliasId());
        assertEquals(1, countRows("select count(*) from twin_search_predicate where twin_search_id = ?", copy.getId()));
        assertEquals(sort != null ? 1 : 0, countRows("select count(*) from twin_search_sort where twin_search_id = ?", copy.getId()));
        TwinSearchAliasDuplicate aliasDuplicate = new TwinSearchAliasDuplicate();
        aliasDuplicate.setOriginalEntityId(alias.getId());
        aliasDuplicate.setNewKey("alias_two");
        TwinSearchAliasEntity aliasCopy = twinSearchAliasDuplicateService.duplicate(aliasDuplicate);
        flushAndClear();
        assertEquals("alias_two", aliasCopy.getAlias());
        assertEquals(2801, aliasCopy.getTwinSearchDetectorFeaturerId());

        // export: alias, header, predicates, sorts
        String sql = twinSearchConfigExportService.exportToSql(Set.of(header.getId()), true, true, true);
        assertTrue(sql.contains(alias.getId().toString()));
        assertTrue(sql.contains(predicate.getId().toString()));
        assertTrue(sql.indexOf("twin_search_alias") < sql.indexOf("twin_search_predicate"));
        if (sort != null)
            assertTrue(sql.contains(sort.getId().toString()));
        String headerOnly = twinSearchConfigExportService.exportToSql(Set.of(header.getId()), false, false, false);
        assertTrue(headerOnly.contains(header.getId().toString()));
        assertFalse(headerOnly.contains(predicate.getId().toString()));

        // delete: an alias in use is protected; the header takes its predicates and sorts along
        ServiceException aliasInUse = assertThrows(ServiceException.class, () -> twinSearchAliasService.deleteTwinSearchAliases(Set.of(alias.getId())));
        assertEquals(ErrorCodeTwins.TWIN_SEARCH_ALIAS_ALREADY_IN_USE.getCode(), aliasInUse.getErrorCode());
        twinSearchConfigService.deleteTwinSearchConfigs(Set.of(header.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_search where id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_search_predicate where twin_search_id = ?", header.getId()));
        assertEquals(0, countRows("select count(*) from twin_search_sort where twin_search_id = ?", header.getId()));
        twinSearchAliasService.deleteTwinSearchAliases(Set.of(alias.getId()));
        flushAndClear();
        assertEquals(0, countRows("select count(*) from twin_search_alias where id = ?", alias.getId()));
    }

    @Test
    public void systemRowsAreReadableCopyableButNeverEditable() throws Exception {
        UUID systemId = UUID.randomUUID();
        UUID systemPredicateId = UUID.randomUUID();
        jdbcTemplate.update("insert into user_search (id, domain_id, name, force_sorting, user_sorter_featurer_id) values (?, null, 'system', false, 4201)", systemId);
        jdbcTemplate.update("insert into user_search_predicate (id, user_search_id, user_finder_featurer_id) values (?, ?, 4301)", systemPredicateId, systemId);

        assertEquals("system", userSearchConfigService.findEntitySafe(systemId).getName());
        assertEquals(systemId, userSearchPredicateService.findEntitySafe(systemPredicateId).getUserSearchId());
        assertEquals(1L, userSearchConfigSearchService.count(new UserSearchConfigSearch().setIdList(Set.of(systemId))));
        assertEquals(1L, userSearchPredicateSearchService.count(new UserSearchPredicateSearch().setSearchIdList(Set.of(systemId))));

        UserSearchConfigUpdate update = new UserSearchConfigUpdate();
        update.setUserSearchConfig(new UserSearchEntity().setId(systemId).setName("hacked"));
        assertRestricted(() -> userSearchConfigService.updateUserSearchConfigs(List.of(update)));
        assertRestricted(() -> userSearchConfigService.deleteUserSearchConfigs(Set.of(systemId)));
        UserSearchPredicateCreate predicateCreate = new UserSearchPredicateCreate();
        predicateCreate.setUserSearchPredicate(new UserSearchPredicateEntity().setUserSearchId(systemId).setUserFinderFeaturerId(4301)
                .setUserFinderParams(new HashMap<>(Map.of("roleId", UUID.randomUUID().toString(), "exclude", "false"))));
        assertRestricted(() -> userSearchPredicateService.createUserSearchPredicates(List.of(predicateCreate)));
        assertRestricted(() -> userSearchPredicateService.deleteUserSearchPredicates(Set.of(systemPredicateId)));
        UserSearchPredicateDuplicate inPlace = new UserSearchPredicateDuplicate();
        inPlace.setOriginalEntityId(systemPredicateId);
        assertRestricted(() -> userSearchPredicateDuplicateService.duplicate(inPlace));
        assertEquals("system", jdbcTemplate.queryForObject("select name from user_search where id = ?", String.class, systemId));
        assertEquals(1, countRows("select count(*) from user_search_predicate where user_search_id = ?", systemId));

        // a copy of a system search is an ordinary editable search of the current domain
        UserSearchConfigDuplicate duplicate = new UserSearchConfigDuplicate();
        duplicate.setOriginalEntityId(systemId);
        UserSearchEntity copy = userSearchConfigDuplicateService.duplicate(duplicate);
        flushAndClear();
        assertEquals(domainId, copy.getDomainId());
        assertEquals(1, countRows("select count(*) from user_search_predicate where user_search_id = ?", copy.getId()));
        userSearchConfigService.deleteUserSearchConfigs(Set.of(copy.getId()));
    }

    @Test
    public void rowsOfAnotherDomainAreInvisible() throws Exception {
        UUID foreignDomainId = createDomain();
        UUID foreignId = UUID.randomUUID();
        UUID foreignPredicateId = UUID.randomUUID();
        jdbcTemplate.update("insert into user_search (id, domain_id, name, force_sorting, user_sorter_featurer_id) values (?, ?, 'foreign', false, 4201)", foreignId, foreignDomainId);
        jdbcTemplate.update("insert into user_search_predicate (id, user_search_id, user_finder_featurer_id) values (?, ?, 4301)", foreignPredicateId, foreignId);

        assertThrows(ServiceException.class, () -> userSearchConfigService.findEntitySafe(foreignId));
        assertThrows(ServiceException.class, () -> userSearchPredicateService.findEntitySafe(foreignPredicateId));
        assertEquals(0L, userSearchConfigSearchService.count(new UserSearchConfigSearch().setIdList(Set.of(foreignId))));
        assertEquals(0L, userSearchPredicateSearchService.count(new UserSearchPredicateSearch().setIdList(Set.of(foreignPredicateId))));
        assertThrows(ServiceException.class, () -> userSearchConfigService.deleteUserSearchConfigs(Set.of(foreignId)));
        assertThrows(ServiceException.class, () -> userSearchPredicateService.deleteUserSearchPredicates(Set.of(foreignPredicateId)));
        UserSearchPredicateCreate predicateCreate = new UserSearchPredicateCreate();
        predicateCreate.setUserSearchPredicate(new UserSearchPredicateEntity().setUserSearchId(foreignId).setUserFinderFeaturerId(4301)
                .setUserFinderParams(new HashMap<>(Map.of("roleId", UUID.randomUUID().toString(), "exclude", "false"))));
        assertThrows(ServiceException.class, () -> userSearchPredicateService.createUserSearchPredicates(List.of(predicateCreate)));
        assertThrows(ServiceException.class, () -> userSearchConfigExportService.exportToSql(Set.of(foreignId), true));
        assertEquals(1, countRows("select count(*) from user_search where id = ?", foreignId));
        assertEquals(1, countRows("select count(*) from user_search_predicate where user_search_id = ?", foreignId));
    }

    private void assertRestricted(org.junit.jupiter.api.function.Executable executable) {
        ServiceException se = assertThrows(ServiceException.class, executable);
        assertEquals(ErrorCodeTwins.CONFIGURED_SEARCH_UPDATE_RESTRICTED.getCode(), se.getErrorCode());
    }
}
