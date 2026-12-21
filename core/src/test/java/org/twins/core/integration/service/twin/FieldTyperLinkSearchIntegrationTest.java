package org.twins.core.integration.service.twin;

import jakarta.persistence.EntityManager;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.UuidUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.base.BaseIntegrationTest;
import org.twins.core.dao.domain.DomainEntity;
import org.twins.core.dao.domain.DomainRepository;
import org.twins.core.dao.idp.IdentityProviderEntity;
import org.twins.core.dao.idp.IdentityProviderRepository;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.link.LinkRepository;
import org.twins.core.dao.permission.PermissionSchemaEntity;
import org.twins.core.dao.permission.PermissionSchemaRepository;
import org.twins.core.dao.twin.*;
import org.twins.core.dao.twinclass.*;
import org.twins.core.dao.twinflow.TwinflowSchemaEntity;
import org.twins.core.dao.twinflow.TwinflowSchemaRepository;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.dao.user.UserRepository;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.search.TwinFieldValueSearchId;
import org.twins.core.enums.domain.DomainStatus;
import org.twins.core.enums.domain.DomainType;
import org.twins.core.enums.link.LinkStrength;
import org.twins.core.enums.link.LinkType;
import org.twins.core.enums.status.StatusType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.enums.user.UserStatus;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyperLink;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.permission.PermissionService;
import org.twins.core.service.permission.Permissions;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Row-level contract of the link-field twin search (FieldTyperLink.searchBy + TwinSpecification.checkFieldLink)
 * on a real PostgreSQL: the full NULLIFY_MARKER predicate matrix (include/exclude ids, "no link at all",
 * "at least one link", contradictory markers rejected), backward-link fields rejected, and the count-query
 * path of paginated execution.
 * <p>
 * Data: twins a1 --&gt; b1, a2 --&gt; b2 via a forward link (classA is the link src), a3 has no link at all.
 */
@Transactional
public class FieldTyperLinkSearchIntegrationTest extends BaseIntegrationTest {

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
    private LinkRepository linkRepository;
    @Autowired
    private TwinLinkRepository twinLinkRepository;
    @Autowired
    private FieldTyperLink fieldTyperLink;
    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private PermissionService permissionService;

    private UUID userId;
    private UUID domainId;
    private TwinClassEntity classA; // the searched twins' class — the link src
    private TwinClassEntity classB; // the far (dst) twins' class
    private UUID statusAId;
    private UUID statusBId;
    private TwinClassFieldEntity field;       // forward link field on classA
    private TwinClassFieldEntity fieldBackward; // backward link field on classA — search must be rejected
    private TwinEntity a1;
    private TwinEntity a2;
    private TwinEntity a3; // no twin_link of the field's link at all
    private TwinEntity b1;
    private TwinEntity b2;

    private void stubApiUser(UUID domainId, UserEntity user) throws ServiceException {
        ApiUser apiUser = Mockito.mock(ApiUser.class);
        Mockito.when(apiUser.getDomain()).thenReturn(new DomainEntity().setId(domainId));
        Mockito.when(apiUser.getUser()).thenReturn(user);
        Mockito.when(apiUser.getDomainId()).thenReturn(domainId);
        Mockito.when(apiUser.getLocale()).thenReturn(Locale.ENGLISH);
        Mockito.when(authService.getApiUser()).thenReturn(apiUser);
        Mockito.when(permissionService.currentUserHasPermission(Mockito.any(Permissions.class))).thenReturn(true);
    }

    @BeforeEach
    public void setupData() throws ServiceException {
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

        classA = twinClass("TEST_LINK_SEARCH_CLASS_A");
        classB = twinClass("TEST_LINK_SEARCH_CLASS_B");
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
                .setAncestorTwinClassId(classA.getId())
                .setAttachmentsStorageUsedCount(0L)
                .setAttachmentsStorageUsedSize(0L)
                .setDomainUserInitiatorFeaturerId(3401)
                .setBusinessAccountInitiatorFeaturerId(3401));
        entityManager.flush();

        classA.setDomainId(domainId);
        classB.setDomainId(domainId);
        twinClassRepository.saveAll(List.of(classA, classB));

        stubApiUser(domainId, user);

        statusAId = twinStatus(classA, "TEST_STATUS_A");
        statusBId = twinStatus(classB, "TEST_STATUS_B");

        // forward link for classA: classA is the src, classB is the dst
        UUID forwardLinkId = UUID.randomUUID();
        linkRepository.save(new LinkEntity()
                .setId(forwardLinkId)
                .setDomainId(domainId)
                .setSrcTwinClassId(classA.getId())
                .setSrcTwinClassInheritable(false)
                .setDstTwinClassId(classB.getId())
                .setDstTwinClassInheritable(false)
                .setType(LinkType.ManyToMany)
                .setLinkStrengthId(LinkStrength.OPTIONAL)
                .setCreatedByUserId(userId));
        // backward link for classA: classB is the src, classA is the dst — a field on classA over this link is backward
        UUID backwardLinkId = UUID.randomUUID();
        linkRepository.save(new LinkEntity()
                .setId(backwardLinkId)
                .setDomainId(domainId)
                .setSrcTwinClassId(classB.getId())
                .setSrcTwinClassInheritable(false)
                .setDstTwinClassId(classA.getId())
                .setDstTwinClassInheritable(false)
                .setType(LinkType.ManyToMany)
                .setLinkStrengthId(LinkStrength.OPTIONAL)
                .setCreatedByUserId(userId));

        field = linkField("linked_twin_field", forwardLinkId);
        fieldBackward = linkField("linked_twin_field_backward", backwardLinkId);
        entityManager.flush();

        a1 = twin(classA, statusAId, "a1", 1000);
        a2 = twin(classA, statusAId, "a2", 2000);
        a3 = twin(classA, statusAId, "a3", 3000);
        b1 = twin(classB, statusBId, "b1", 1000);
        b2 = twin(classB, statusBId, "b2", 2000);
        twinRepository.saveAll(List.of(a1, a2, a3, b1, b2));
        twinLinkRepository.save(new TwinLinkEntity()
                .setSrcTwinId(a1.getId()).setDstTwinId(b1.getId()).setLinkId(forwardLinkId));
        twinLinkRepository.save(new TwinLinkEntity()
                .setSrcTwinId(a2.getId()).setDstTwinId(b2.getId()).setLinkId(forwardLinkId));
        entityManager.flush();
    }

    @AfterEach
    public void cleanAuth() {
        authService.removeThreadLocalApiUser();
    }

    private TwinClassEntity twinClass(String key) {
        TwinClassEntity twinClass = new TwinClassEntity()
                .setId(UUID.randomUUID())
                .setDomainId(null) // break the circularity, the real domain is set after the domain save
                .setKey(key)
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
        return twinClass;
    }

    private UUID twinStatus(TwinClassEntity twinClass, String key) {
        UUID id = UUID.randomUUID();
        twinStatusRepository.save(new TwinStatusEntity()
                .setId(id)
                .setTwinClassId(twinClass.getId())
                .setKey(key)
                .setType(StatusType.BASIC));
        return id;
    }

    private TwinClassFieldEntity linkField(String key, UUID linkId) {
        HashMap<String, String> params = new HashMap<>();
        params.put("linkUUID", linkId.toString());
        params.put("longListThreshold", "10");
        TwinClassFieldEntity fieldEntity = new TwinClassFieldEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(classA.getId())
                .setKey(key)
                .setFieldTyperFeaturerId(FieldTyperLink.ID)
                .setFieldTyperParams(params)
                .setRequired(false)
                .setSystem(false)
                .setInheritable(false)
                .setDependentField(false)
                .setHasDependentFields(false)
                .setProjectionField(false)
                .setHasProjectedFields(false);
        twinClassFieldRepository.save(fieldEntity);
        return fieldEntity;
    }

    private TwinEntity twin(TwinClassEntity twinClass, UUID statusId, String name, long createdAtMillis) {
        return new TwinEntity()
                .setId(UUID.randomUUID())
                .setTwinClassId(twinClass.getId())
                .setTwinStatusId(statusId)
                .setName(name)
                .setCreatedByUserId(userId)
                .setOwnerUserId(userId)
                .setCreatedAt(Timestamp.from(Instant.ofEpochMilli(createdAtMillis)));
    }

    private List<TwinEntity> search(TwinClassFieldEntity fieldEntity, Set<UUID> idList, Set<UUID> idExcludeList) throws ServiceException {
        TwinFieldValueSearchId search = new TwinFieldValueSearchId()
                .setIdList(idList)
                .setIdExcludeList(idExcludeList);
        // setTwinClassFieldEntity is inherited from TwinFieldSearch and chain-returns the base type,
        // so it can not be part of the TwinFieldValueSearchId builder chain
        search.setTwinClassFieldEntity(fieldEntity);
        return twinRepository.findAll(fieldTyperLink.searchBy(search));
    }

    private static Set<UUID> idsOf(List<TwinEntity> twins) {
        Set<UUID> ids = new HashSet<>();
        for (TwinEntity twinEntity : twins)
            ids.add(twinEntity.getId());
        return ids;
    }

    @Test
    public void idListMatchesTwinsLinkedToTheGivenDstTwins() throws Exception {
        assertEquals(Set.of(a1.getId()), idsOf(search(field, Set.of(b1.getId()), null)));
        assertEquals(Set.of(a1.getId(), a2.getId()), idsOf(search(field, Set.of(b1.getId(), b2.getId()), null)));
        // a twin of the searched class can never be matched by a far-twin id
        assertEquals(Set.of(), idsOf(search(field, Set.of(a3.getId()), null)));
    }

    @Test
    public void idExcludeListDropsTwinsLinkedToTheGivenDstTwins() throws Exception {
        assertEquals(Set.of(a2.getId(), a3.getId()), idsOf(search(field, null, Set.of(b1.getId()))));
    }

    @Test
    public void nullifyMarkerInIdListMeansNoLinkAtAll() throws Exception {
        assertEquals(Set.of(a3.getId()), idsOf(search(field, Set.of(UuidUtils.NULLIFY_MARKER), null)));
    }

    @Test
    public void nullifyMarkerInIdExcludeListMeansAtLeastOneLink() throws Exception {
        assertEquals(Set.of(a1.getId(), a2.getId()), idsOf(search(field, null, Set.of(UuidUtils.NULLIFY_MARKER))));
    }

    @Test
    public void nullifyMarkerInBothListsIsRejected() throws Exception {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> search(field, Set.of(UuidUtils.NULLIFY_MARKER), Set.of(UuidUtils.NULLIFY_MARKER)));
        assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), exception.getErrorCode());
    }

    @Test
    public void emptySearchReturnsAllTwinsAndWorksThroughThePaginatedCountQuery() throws Exception {
        TwinFieldValueSearchId search = new TwinFieldValueSearchId();
        search.setTwinClassFieldEntity(field);
        Page<TwinEntity> page = twinRepository.findAll(fieldTyperLink.searchBy(search), PageRequest.of(0, 2));
        // the count query re-invokes the specification: the EXISTS subquery must compose there too
        assertEquals(3, page.getTotalElements());
        assertEquals(2, page.getContent().size());
        assertFalse(idsOf(page.getContent()).isEmpty());
    }

    @Test
    public void backwardLinkFieldSearchIsRejected() {
        ServiceException exception = assertThrows(ServiceException.class,
                () -> search(fieldBackward, Set.of(b1.getId()), null));
        assertEquals(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED.getCode(), exception.getErrorCode());
        assertTrue(exception.getMessage().contains("forward links only"), exception.getMessage());
    }
}
