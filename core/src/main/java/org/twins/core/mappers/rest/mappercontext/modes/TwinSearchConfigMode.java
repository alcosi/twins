package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;

@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum TwinSearchConfigMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @FieldNameConstants.Include SHORT(1),
    @FieldNameConstants.Include DETAILED(2);

    final int priority;

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearchHead2TwinSearchMode implements MapperModePointer<TwinSearchConfigMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public TwinSearchConfigMode point() {
            return switch (this) {
                case HIDE -> TwinSearchConfigMode.HIDE;
                case SHORT -> TwinSearchConfigMode.SHORT;
                case DETAILED -> TwinSearchConfigMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearchPredicate2TwinSearchMode implements MapperModePointer<TwinSearchConfigMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public TwinSearchConfigMode point() {
            return switch (this) {
                case HIDE -> TwinSearchConfigMode.HIDE;
                case SHORT -> TwinSearchConfigMode.SHORT;
                case DETAILED -> TwinSearchConfigMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearchSort2TwinSearchMode implements MapperModePointer<TwinSearchConfigMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public TwinSearchConfigMode point() {
            return switch (this) {
                case HIDE -> TwinSearchConfigMode.HIDE;
                case SHORT -> TwinSearchConfigMode.SHORT;
                case DETAILED -> TwinSearchConfigMode.DETAILED;
            };
        }
    }
}
