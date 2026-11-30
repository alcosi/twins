package org.twins.face.mappers.rest.bc;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerMode;

public class FaceBC001Modes {
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FaceBC001Item2TwinPointerMode implements MapperModePointer<TwinPointerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);
        final int priority;

        @Override
        public TwinPointerMode point() {
            return switch (this) {
                case HIDE -> TwinPointerMode.HIDE;
                case SHORT -> TwinPointerMode.SHORT;
                case DETAILED -> TwinPointerMode.DETAILED;
            };
        }
    }
}
