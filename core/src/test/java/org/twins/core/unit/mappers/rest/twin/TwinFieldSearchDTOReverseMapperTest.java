package org.twins.core.mappers.rest.twin;

import org.cambium.common.util.UuidUtils;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.domain.search.TwinFieldValueSearchList;
import org.twins.core.domain.search.TwinFieldValueSearchUser;
import org.twins.core.dto.rest.twin.TwinFieldSearchListDTOv1;
import org.twins.core.dto.rest.twin.TwinFieldSearchUserDTOv1;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The NULLIFY_MARKER ("value is not set") travels through the mapper untouched: it is interpreted
 * by the field search specification, not by the mapper.
 */
class TwinFieldSearchDTOReverseMapperTest extends BaseUnitTest {

    private final TwinFieldSearchDTOReverseMapper mapper = new TwinFieldSearchDTOReverseMapper();

    @Test
    void convert_listSearch_keepsTheNullifyMarkerInTheOptionLists() throws Exception {
        TwinFieldValueSearchList search = (TwinFieldValueSearchList) mapper.convert(new TwinFieldSearchListDTOv1()
                .optionsAnyOfList(Set.of(UuidUtils.NULLIFY_MARKER))
                .optionsNoAnyOfList(Set.of(UuidUtils.NULLIFY_MARKER)), null);

        assertEquals(Set.of(UuidUtils.NULLIFY_MARKER), search.getOptionsAnyOfList());
        assertEquals(Set.of(UuidUtils.NULLIFY_MARKER), search.getOptionsNoAnyOfList());
    }

    @Test
    void convert_userSearch_keepsTheNullifyMarkerInTheIdLists() throws Exception {
        TwinFieldValueSearchUser search = (TwinFieldValueSearchUser) mapper.convert(new TwinFieldSearchUserDTOv1()
                .idList(Set.of(UuidUtils.NULLIFY_MARKER))
                .idExcludeList(Set.of(UuidUtils.NULLIFY_MARKER)), null);

        assertEquals(Set.of(UuidUtils.NULLIFY_MARKER), search.getIdList());
        assertEquals(Set.of(UuidUtils.NULLIFY_MARKER), search.getIdExcludeList());
    }
}
