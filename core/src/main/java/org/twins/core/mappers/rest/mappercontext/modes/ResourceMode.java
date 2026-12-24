package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;

/**
 * Root mode of ResourceRestDTOMapper. The mapper has no mode-dependent branches (the resource DTO is
 * small and always mapped in full) and the enum is intentionally NOT bound via @MapperModeBinding —
 * a showResourceMode request param would be inert. It exists as the pointer target for resource
 * relations and as the registry default show mode.
 */
@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum ResourceMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @FieldNameConstants.Include SHORT(1),
    @FieldNameConstants.Include DETAILED(2);

    final int priority;

    /**
     * Shared pointer for face icon resource relations (iconResourceId, adminAreaIconResourceId and
     * friends): one knob for every face component — the relation semantics are identical everywhere.
     */
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FaceVariant2ResourceMode implements MapperModePointer<ResourceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public ResourceMode point() {
            return switch (this) {
                case HIDE -> ResourceMode.HIDE;
                case SHORT -> ResourceMode.SHORT;
                case DETAILED -> ResourceMode.DETAILED;
            };
        }
    }

    /**
     * Pointer for the twin class icon resource relations (iconLightResourceId, iconDarkResourceId).
     */
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClass2ResourceMode implements MapperModePointer<ResourceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public ResourceMode point() {
            return switch (this) {
                case HIDE -> ResourceMode.HIDE;
                case SHORT -> ResourceMode.SHORT;
                case DETAILED -> ResourceMode.DETAILED;
            };
        }
    }

    /**
     * Pointer for the twin status icon resource relations (iconLightResourceId, iconDarkResourceId).
     */
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinStatus2ResourceMode implements MapperModePointer<ResourceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public ResourceMode point() {
            return switch (this) {
                case HIDE -> ResourceMode.HIDE;
                case SHORT -> ResourceMode.SHORT;
                case DETAILED -> ResourceMode.DETAILED;
            };
        }
    }

    /**
     * Pointer for the twin icon resource relation (iconResourceId, resolved: own icon or the twin class fallback).
     */
    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum Twin2ResourceMode implements MapperModePointer<ResourceMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public ResourceMode point() {
            return switch (this) {
                case HIDE -> ResourceMode.HIDE;
                case SHORT -> ResourceMode.SHORT;
                case DETAILED -> ResourceMode.DETAILED;
            };
        }
    }
}
