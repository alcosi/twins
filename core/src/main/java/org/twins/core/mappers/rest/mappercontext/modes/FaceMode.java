package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;
import org.twins.core.service.permission.Permissions;

@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum FaceMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @FieldNameConstants.Include SHORT(1),
    @FieldNameConstants.Include DETAILED(2),
    // superset of DETAILED for the admin area: raw entity columns (config FK ids) are mapped additionally;
    // face mappers must gate this mode with Permissions.FACE_MANAGE
    @ProtectedBy (value = Permissions.FACE_MANAGE)
    @FieldNameConstants.Include MANAGED(3);

    final int priority;

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum DomainNavbar2FaceMode implements MapperModePointer<FaceMode> {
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
    public enum TwinClassPage2FaceMode implements MapperModePointer<FaceMode> {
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
    public enum Twin2FaceMode implements MapperModePointer<FaceMode> {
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
    public enum ModalFace2FaceMode implements MapperModePointer<FaceMode> {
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
