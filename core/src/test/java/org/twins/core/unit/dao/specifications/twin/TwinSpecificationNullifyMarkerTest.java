package org.twins.core.dao.specifications.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.UuidUtils;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.search.TwinFieldValueSearchList;
import org.twins.core.domain.search.TwinFieldValueSearchUser;
import org.twins.core.exception.ErrorCodeTwins;

import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Validation of the NULLIFY_MARKER ("value is not set") in the datalist and the user field search
 * (the link field search is covered by FieldTyperLinkSearchTest). Only the eager validation is
 * checked here: the marker predicates themselves need a database.
 */
class TwinSpecificationNullifyMarkerTest extends BaseUnitTest {

    private final TwinClassFieldEntity field = new TwinClassFieldEntity()
            .setId(UUID.randomUUID())
            .setKey("workType")
            .setTwinClassId(UUID.randomUUID());

    private TwinFieldValueSearchList listSearch() {
        TwinFieldValueSearchList search = new TwinFieldValueSearchList();
        search.setTwinClassFieldEntity(field);
        return search;
    }

    private TwinFieldValueSearchUser userSearch() {
        TwinFieldValueSearchUser search = new TwinFieldValueSearchUser();
        search.setTwinClassFieldEntity(field);
        return search;
    }

    private static Set<UUID> marker() {
        return Set.of(UuidUtils.NULLIFY_MARKER);
    }

    private static Set<UUID> markerAnd(UUID id) {
        return Set.of(UuidUtils.NULLIFY_MARKER, id);
    }

    private static void assertRejected(ThrowingRunnable request, String listName) {
        ServiceException exception = assertThrows(ServiceException.class, request::run);
        assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), exception.getErrorCode());
        assertTrue(exception.getMessage().contains(listName), exception.getMessage());
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    @Nested
    class ListField {

        @Test
        void checkFieldList_markerAloneInAnyList_isAccepted() throws ServiceException {
            assertNotNull(TwinSpecification.checkFieldList(listSearch().setOptionsAnyOfList(marker())));
            assertNotNull(TwinSpecification.checkFieldList(listSearch().setOptionsAllOfList(marker())));
            assertNotNull(TwinSpecification.checkFieldList(listSearch().setOptionsNoAnyOfList(marker())));
            assertNotNull(TwinSpecification.checkFieldList(listSearch().setOptionsNoAllOfList(marker())));
        }

        @Test
        void checkFieldList_markerCombinedWithOptionIdsInTheSameList_isRejected() {
            UUID optionId = UUID.randomUUID();

            assertRejected(() -> TwinSpecification.checkFieldList(listSearch().setOptionsAnyOfList(markerAnd(optionId))), "optionsAnyOfList");
            assertRejected(() -> TwinSpecification.checkFieldList(listSearch().setOptionsAllOfList(markerAnd(optionId))), "optionsAllOfList");
            assertRejected(() -> TwinSpecification.checkFieldList(listSearch().setOptionsNoAnyOfList(markerAnd(optionId))), "optionsNoAnyOfList");
            assertRejected(() -> TwinSpecification.checkFieldList(listSearch().setOptionsNoAllOfList(markerAnd(optionId))), "optionsNoAllOfList");
        }

        @Test
        void checkFieldList_markerInIncludeAndExcludeLists_isRejected() {
            // "no value at all" AND "at least one value" is a contradiction — an explicit error, not a silently ignored list
            TwinFieldValueSearchList search = listSearch()
                    .setOptionsAnyOfList(marker())
                    .setOptionsNoAnyOfList(marker());

            ServiceException exception = assertThrows(ServiceException.class, () -> TwinSpecification.checkFieldList(search));

            assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), exception.getErrorCode());
            assertTrue(exception.getMessage().contains("include and exclude"), exception.getMessage());
        }

        @Test
        void checkFieldList_markerCombinedWithOptionIdsOfAnotherIncludeList_isRejected() {
            // "no value at all" AND "has the option" is a contradiction — the option ids must not be silently dropped
            UUID optionId = UUID.randomUUID();

            assertRejected(() -> TwinSpecification.checkFieldList(listSearch()
                    .setOptionsAnyOfList(marker()).setOptionsAllOfList(Set.of(optionId))), "another include list");
            assertRejected(() -> TwinSpecification.checkFieldList(listSearch()
                    .setOptionsAllOfList(marker()).setOptionsAnyOfList(Set.of(optionId))), "another include list");
        }

        @Test
        void checkFieldList_markerWithOptionIdsInExcludeLists_isAccepted() throws ServiceException {
            // a marker combines with real option ids of exclude lists: "no value at all" with them
            // (a twin without any value has nothing to exclude), or "at least one value" with them
            UUID optionId = UUID.randomUUID();

            assertNotNull(TwinSpecification.checkFieldList(listSearch()
                    .setOptionsAnyOfList(marker()).setOptionsNoAnyOfList(Set.of(optionId))));
            assertNotNull(TwinSpecification.checkFieldList(listSearch()
                    .setOptionsNoAllOfList(marker()).setOptionsNoAnyOfList(Set.of(optionId))));
        }

        @Test
        void checkFieldList_searchWithoutMarker_isAccepted() throws ServiceException {
            UUID optionId = UUID.randomUUID();

            Specification<TwinEntity> specification = TwinSpecification.checkFieldList(listSearch()
                    .setOptionsAnyOfList(Set.of(optionId))
                    .setOptionsNoAllOfList(Set.of(UUID.randomUUID())));

            assertNotNull(specification);
        }
    }

    @Nested
    class UserField {

        @Test
        void checkFieldUser_markerAloneInAList_isAccepted() throws ServiceException {
            assertNotNull(TwinSpecification.checkFieldUser(userSearch().setIdList(marker())));
            assertNotNull(TwinSpecification.checkFieldUser(userSearch().setIdExcludeList(marker())));
        }

        @Test
        void checkFieldUser_markerCombinedWithUserIdsInTheSameList_isRejected() {
            UUID valueUserId = UUID.randomUUID();

            assertRejected(() -> TwinSpecification.checkFieldUser(userSearch().setIdList(markerAnd(valueUserId))), "idList");
            assertRejected(() -> TwinSpecification.checkFieldUser(userSearch().setIdExcludeList(markerAnd(valueUserId))), "idExcludeList");
        }

        @Test
        void checkFieldUser_markerInBothLists_isRejected() {
            TwinFieldValueSearchUser search = userSearch().setIdList(marker()).setIdExcludeList(marker());

            ServiceException exception = assertThrows(ServiceException.class, () -> TwinSpecification.checkFieldUser(search));

            assertEquals(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT.getCode(), exception.getErrorCode());
            assertTrue(exception.getMessage().contains("both idList and idExcludeList"), exception.getMessage());
        }
    }
}
