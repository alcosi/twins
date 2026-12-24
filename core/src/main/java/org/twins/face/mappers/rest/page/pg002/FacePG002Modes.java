package org.twins.face.mappers.rest.page.pg002;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;

/**
 * Show modes of the PG002 config mappers. The config itself is rendered the same way on every request — there
 * is no detail mode and no collection mode; the modes only decide which related objects are added.
 */
public class FacePG002Modes {
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FacePG002Widget2FaceMode implements MapperModePointer<FaceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2),
        // inherits the @ProtectedBy(FACE_MANAGE) gate from the pointed FaceMode.MANAGED via the pointer chain
        @FieldNameConstants.Include MANAGED(3);

        final int priority;

        @Override
        public FaceMode point() {
            return switch (this) {
                case HIDE -> FaceMode.HIDE;
                case SHORT -> FaceMode.SHORT;
                case DETAILED -> FaceMode.DETAILED;
                case MANAGED -> FaceMode.MANAGED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FacePG002TabWidget2FaceMode implements MapperModePointer<FaceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2),
        // inherits the @ProtectedBy(FACE_MANAGE) gate from the pointed FaceMode.MANAGED via the pointer chain
        @FieldNameConstants.Include MANAGED(3);

        final int priority;

        @Override
        public FaceMode point() {
            return switch (this) {
                case HIDE -> FaceMode.HIDE;
                case SHORT -> FaceMode.SHORT;
                case DETAILED -> FaceMode.DETAILED;
                case MANAGED -> FaceMode.MANAGED;
            };
        }
    }
}
