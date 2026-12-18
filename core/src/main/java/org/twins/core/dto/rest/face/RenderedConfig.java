package org.twins.core.dto.rest.face;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a field of a face component DTO that embeds nested child DTOs carrying the user-facing
 * config the FE renders directly.
 * <p>
 * Unlike the core DTO convention (flat ids + {@code @RelatedObject}/postpone; child entities of an
 * aggregate are NOT reachable from the parent DTO), face components embed their child config - but
 * only the config already resolved for the request context: the variant picked by the validator
 * rule for the current twin, permissions applied.
 * <p>
 * Config-management flavored data (listings of ALL variants, raw admin config) must NOT be
 * embedded here even under a MANAGED gate - it belongs to dedicated search APIs of the child
 * entity, as everywhere in core.
 */
@Target({ElementType.FIELD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RenderedConfig {
}
