package org.cambium.featurer.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(value = ElementType.TYPE)
@Retention(value = RetentionPolicy.RUNTIME)
public @interface Featurer {
    int id();

    String name();

    String description();

    /**
     * Marks the featurer as a development/test stub that must not run in production.
     * When {@code twins.dev-mode.enabled=false} (the default) FeaturerService rejects
     * both resolving and assigning such featurer.
     */
    boolean notForProduction() default false;
}
