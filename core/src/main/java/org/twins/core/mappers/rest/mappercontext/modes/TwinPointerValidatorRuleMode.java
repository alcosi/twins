package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;

@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum TwinPointerValidatorRuleMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @FieldNameConstants.Include SHORT(1),
    @FieldNameConstants.Include DETAILED(2);

    final int priority;

    /**
     * Shared pointer for the FaceVariantEntity.twinPointerValidatorRuleId relation: one knob for every
     * face component (widgets, pages, navbar, breadcrumbs) instead of a per-component enum — the
     * relation semantics are identical for all face variants.
     */
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FaceVariant2TwinPointerValidatorRuleMode implements MapperModePointer<TwinPointerValidatorRuleMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public TwinPointerValidatorRuleMode point() {
            return switch (this) {
                case HIDE -> TwinPointerValidatorRuleMode.HIDE;
                case SHORT -> TwinPointerValidatorRuleMode.SHORT;
                case DETAILED -> TwinPointerValidatorRuleMode.DETAILED;
            };
        }
    }
}
