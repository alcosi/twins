package org.twins.core.featurer.twin.validator;

import org.cambium.common.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinEntity;

import java.util.List;
import java.util.Properties;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TwinValidatorTwinInstanceOfClassTest extends BaseUnitTest {

    private TwinValidatorTwinInstanceOfClass validator;

    @BeforeEach
    void setUp() {
        validator = new TwinValidatorTwinInstanceOfClass();
    }

    @Nested
    class IsValid {

        @Test
        void isValid_twinClassInSet_returnsValid() throws ServiceException {
            var classId = UUID.randomUUID();
            var twin = new TwinEntity();
            twin.setId(UUID.randomUUID());
            twin.setTwinClassId(classId);

            var props = new Properties();
            props.put("classIds", classId.toString());

            var result = validator.isValid(props, List.of(twin), false);

            assertTrue(result.getTwinsResults().get(twin.getId()).isValid());
        }

        @Test
        void isValid_twinClassNotInSet_returnsInvalid() throws ServiceException {
            var twin = new TwinEntity();
            twin.setId(UUID.randomUUID());
            twin.setTwinClassId(UUID.randomUUID());

            var props = new Properties();
            props.put("classIds", UUID.randomUUID().toString());

            var result = validator.isValid(props, List.of(twin), false);

            assertFalse(result.getTwinsResults().get(twin.getId()).isValid());
        }

        @Test
        void isValid_twinClassInSet_inverted_returnsInvalid() throws ServiceException {
            var classId = UUID.randomUUID();
            var twin = new TwinEntity();
            twin.setId(UUID.randomUUID());
            twin.setTwinClassId(classId);

            var props = new Properties();
            props.put("classIds", classId.toString());

            var result = validator.isValid(props, List.of(twin), true);

            assertFalse(result.getTwinsResults().get(twin.getId()).isValid());
        }

        @Test
        void isValid_nullTwinClass_returnsInvalid() throws ServiceException {
            var twin = new TwinEntity();
            twin.setId(UUID.randomUUID());

            var props = new Properties();
            props.put("classIds", UUID.randomUUID().toString());

            var result = validator.isValid(props, List.of(twin), false);

            assertFalse(result.getTwinsResults().get(twin.getId()).isValid());
        }
    }
}
