package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.specifications.twin.TwinSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.search.TwinFieldValueSearchId;
import org.twins.core.exception.ErrorCodeTwins;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

class FieldTyperLinkSearchTest extends BaseUnitTest {

    @Mock
    private FeaturerService featurerService;

    private FieldTyperLink fieldTyper;

    private final UUID linkId = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @BeforeEach
    void setUp() throws Exception {
        fieldTyper = new FieldTyperLink();
        setField(fieldTyper, "featurerService", featurerService);
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        var field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private Field findField(Class<?> clazz, String fieldName) {
        while (clazz != null) {
            try {
                return clazz.getDeclaredField(fieldName);
            } catch (NoSuchFieldException e) {
                clazz = clazz.getSuperclass();
            }
        }
        throw new RuntimeException("Field not found: " + fieldName);
    }

    /**
     * The real FeaturerService.extractProperties injects the annotation defaultValue into the Properties for
     * absent optional params (isForward defaults to "true"), so the mocked props mirror that contract:
     * the isForward key is always present after extraction.
     */
    private TwinFieldValueSearchId buildSearch(Set<UUID> idList, Set<UUID> idExcludeList, String isForwardParamValue) throws ServiceException {
        var params = new HashMap<String, String>();
        params.put("linkUUID", linkId.toString());
        if (isForwardParamValue != null)
            params.put("isForward", isForwardParamValue);
        var twinClassField = new TwinClassFieldEntity();
        twinClassField.setId(UUID.randomUUID());
        twinClassField.setKey("linkedTwinField");
        twinClassField.setTwinClassId(UUID.randomUUID());
        twinClassField.setFieldTyperParams(params);
        var props = new Properties();
        props.setProperty("linkUUID", linkId.toString());
        props.setProperty("isForward", isForwardParamValue != null ? isForwardParamValue : "true");
        when(featurerService.extractProperties(eq(fieldTyper), same(params))).thenReturn(props);
        // setTwinClassFieldEntity is inherited from TwinFieldSearch and chain-returns the base type,
        // so it can not be part of the TwinFieldValueSearchId builder chain
        TwinFieldValueSearchId search = new TwinFieldValueSearchId()
                .setIdList(idList)
                .setIdExcludeList(idExcludeList);
        search.setTwinClassFieldEntity(twinClassField);
        return search;
    }

    private TwinFieldValueSearchId buildSearch(Set<UUID> idList, Set<UUID> idExcludeList) throws ServiceException {
        return buildSearch(idList, idExcludeList, null);
    }

    @Nested
    class Delegation {

        @Test
        void searchBy_delegatesToCheckFieldLinkWithLinkIdFromParams() throws ServiceException {
            var search = buildSearch(Set.of(UUID.randomUUID()), null);
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                var result = fieldTyper.searchBy(search);

                assertSame(specMock, result);
                twinSpecStatic.verify(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId)));
            }
            verify(featurerService).extractProperties(eq(fieldTyper), same(search.getTwinClassFieldEntity().getFieldTyperParams()));
        }

        @Test
        void searchBy_isForwardParamOmitted_defaultsToForwardAndDelegates() throws ServiceException {
            var search = buildSearch(Set.of(UUID.randomUUID()), null, null);
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                assertSame(specMock, fieldTyper.searchBy(search));
            }
        }

        @Test
        void searchBy_isForwardTrueExplicitly_delegates() throws ServiceException {
            var search = buildSearch(Set.of(UUID.randomUUID()), null, "true");
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                assertSame(specMock, fieldTyper.searchBy(search));
            }
        }

        @Test
        void searchBy_nullifyMarkerAloneInIdList_delegates() throws ServiceException {
            var search = buildSearch(Set.of(UuidUtils.NULLIFY_MARKER), null);
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                assertSame(specMock, fieldTyper.searchBy(search));
            }
        }

        @Test
        void searchBy_nullifyMarkerAloneInIdExcludeList_delegates() throws ServiceException {
            var search = buildSearch(null, Set.of(UuidUtils.NULLIFY_MARKER));
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                assertSame(specMock, fieldTyper.searchBy(search));
            }
        }

        @Test
        void searchBy_emptySearch_delegates() throws ServiceException {
            var search = buildSearch(null, null);
            try (var twinSpecStatic = mockStatic(TwinSpecification.class)) {
                Specification<TwinEntity> specMock = mock();
                twinSpecStatic.when(() -> TwinSpecification.checkFieldLink(same(search), eq(linkId))).thenReturn(specMock);

                assertSame(specMock, fieldTyper.searchBy(search));
            }
        }
    }

    @Nested
    class NullifyMarkerValidation {

        @Test
        void searchBy_markerMixedWithIdsInIdList_throws() throws ServiceException {
            var search = buildSearch(Set.of(UuidUtils.NULLIFY_MARKER, UUID.randomUUID()), null);

            var ex = assertThrows(ServiceException.class, () -> fieldTyper.searchBy(search));

            assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), ex.getErrorCode());
            assertTrue(ex.getMessage().contains("idList"), ex.getMessage());
        }

        @Test
        void searchBy_markerMixedWithIdsInIdExcludeList_throws() throws ServiceException {
            var search = buildSearch(null, Set.of(UuidUtils.NULLIFY_MARKER, UUID.randomUUID()));

            var ex = assertThrows(ServiceException.class, () -> fieldTyper.searchBy(search));

            assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), ex.getErrorCode());
            assertTrue(ex.getMessage().contains("idExcludeList"), ex.getMessage());
        }

        @Test
        void searchBy_markerInBothLists_throws() throws ServiceException {
            // "no link at all" AND "at least one link" is a contradiction — must be a 400, not a silent empty result
            var search = buildSearch(Set.of(UuidUtils.NULLIFY_MARKER), Set.of(UuidUtils.NULLIFY_MARKER));

            var ex = assertThrows(ServiceException.class, () -> fieldTyper.searchBy(search));

            assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), ex.getErrorCode());
            assertTrue(ex.getMessage().contains("both idList and idExcludeList"), ex.getMessage());
        }
    }

    @Nested
    class IsForwardParamValidation {

        @Test
        void searchBy_backwardLinkField_throws() throws ServiceException {
            // a backward link field displays the link src twin while the search matches dst — reject, do not lie silently
            var search = buildSearch(Set.of(UUID.randomUUID()), null, "false");

            var ex = assertThrows(ServiceException.class, () -> fieldTyper.searchBy(search));

            assertEquals(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED.getCode(), ex.getErrorCode());
            assertTrue(ex.getMessage().contains("isForward=false"), ex.getMessage());
        }
    }

    @Nested
    class SearchObjectValidation {

        @Test
        void searchBy_twinClassFieldEntityNotSet_throws() {
            TwinFieldValueSearchId search = new TwinFieldValueSearchId().setIdList(Set.of(UUID.randomUUID()));

            var ex = assertThrows(ServiceException.class, () -> fieldTyper.searchBy(search));

            assertEquals(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED.getCode(), ex.getErrorCode());
            assertTrue(ex.getMessage().contains("twinClassFieldEntity is not set"), ex.getMessage());
        }
    }
}
