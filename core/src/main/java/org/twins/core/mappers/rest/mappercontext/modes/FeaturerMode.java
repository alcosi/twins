package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.mappers.rest.mappercontext.MapperModePointer;

@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum FeaturerMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @FieldNameConstants.Include SHORT(1),
    @FieldNameConstants.Include DETAILED(2);

    final int priority;

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClass2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassField2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum Trigger2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinValidator2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassFieldValidator2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FactoryPipelineStep2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }

    }@Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FactoryCondition2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum FactoryMultiplier2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum DomainUserGroupManager2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TransitionTrigger2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum Projection2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum Scheduler2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum HistoryNotificationRecipientCollector2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinTrigger2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassFieldRule2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinPointer2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum NotificationChannel2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum DomainBusinessAccountInitiator2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum Storage2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassFieldSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassFieldSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinSearchAlias2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinClassSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum UserSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum UserSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum DataListOptionSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum DataListOptionSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinCommentSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinCommentSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinStatusSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum TwinStatusSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum WorklogSearch2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }

    @Getter
    @AllArgsConstructor
    @FieldNameConstants(onlyExplicitlyIncluded = true)
    public enum WorklogSearchPredicate2FeaturerMode implements MapperModePointer<FeaturerMode> {
        @FieldNameConstants.Include HIDE(0),
        @FieldNameConstants.Include SHORT(1),
        @FieldNameConstants.Include DETAILED(2);

        final int priority;

        @Override
        public FeaturerMode point() {
            return switch (this) {
                case HIDE -> FeaturerMode.HIDE;
                case SHORT -> FeaturerMode.SHORT;
                case DETAILED -> FeaturerMode.DETAILED;
            };
        }
    }
}
