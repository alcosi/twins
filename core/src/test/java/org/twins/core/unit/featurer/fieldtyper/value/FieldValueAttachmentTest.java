package org.twins.core.unit.featurer.fieldtyper.value;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.featurer.fieldtyper.value.FieldValueAttachment;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FieldValueAttachment is the visible marker for field-scoped attachments managed
 * through the attachment API. It stays empty/undefined for the fields payload while
 * remaining present in twin fieldsMap so clients can read editable.
 */
class FieldValueAttachmentTest extends BaseUnitTest {

    private TwinClassFieldEntity field;

    @BeforeEach
    void setUp() {
        field = new TwinClassFieldEntity();
    }

    @Nested
    class MarkerSemantics {

        @Test
        void isAlwaysUndefinedAndNotCleared() {
            var value = new FieldValueAttachment(field);

            assertTrue(value.isUndefined());
            assertFalse(value.isCleared());
            assertTrue(value.isEmpty());
        }

        @Test
        void hasValue_alwaysFalse() {
            var value = new FieldValueAttachment(field);

            assertFalse(value.hasValue("anything"));
            assertFalse(value.hasValue(null));
        }

        @Test
        void undefineAndClear_returnSameInstance() {
            var value = new FieldValueAttachment(field);

            assertSame(value, value.undefine());
            assertSame(value, value.clear());
            assertTrue(value.isUndefined());
            assertFalse(value.isCleared());
        }

        @Test
        void newInstance_isFreshAttachmentMarker() {
            var src = new FieldValueAttachment(field);

            var created = src.newInstance(field);

            assertInstanceOf(FieldValueAttachment.class, created);
            assertNotSame(src, created);
            assertTrue(created.isUndefined());
        }

        @Test
        void copyValueTo_isNoOp() {
            var src = new FieldValueAttachment(field);
            var dst = new FieldValueAttachment(field);

            assertDoesNotThrow(() -> src.copyValueTo(dst));
        }
    }
}
