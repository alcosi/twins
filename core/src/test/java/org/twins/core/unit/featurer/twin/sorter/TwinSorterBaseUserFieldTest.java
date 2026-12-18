package org.twins.core.unit.featurer.twin.sorter;

import org.cambium.common.exception.ServiceException;
import org.hibernate.query.SortDirection;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.twin.sorter.TwinSorterBaseUserField;

import java.util.Properties;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.*;

class TwinSorterBaseUserFieldTest {

    private final TwinSorterBaseUserField sorter = new TwinSorterBaseUserField();

    @Test
    void unknownFieldFailsFastInsteadOfASilentOwnerSort() {
        TwinClassFieldEntity field = new TwinClassFieldEntity().setId(UUID.randomUUID());

        ServiceException exception = assertThrows(ServiceException.class,
                () -> sorter.createSort(new Properties(), field, SortDirection.ASCENDING));
        assertEquals(ErrorCodeTwins.TWIN_CLASS_FIELD_SORTER_IS_INCOMPATIBLE.getCode(), exception.getErrorCode());
    }

    @Test
    void theThreeBaseUserFieldsBuildTheirSorts() throws Exception {
        for (UUID fieldId : new UUID[]{
                SystemIds.TwinClassField.Base.OWNER_USER_ID,
                SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID,
                SystemIds.TwinClassField.Base.CREATOR_USER_ID}) {
            Function<Specification<TwinEntity>, Specification<TwinEntity>> sort =
                    sorter.createSort(new Properties(), new TwinClassFieldEntity().setId(fieldId), SortDirection.ASCENDING);
            assertNotNull(sort.apply(null));
        }
    }
}
