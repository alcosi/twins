package org.twins.core.featurer.alias;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.featurer.FeaturerTwins;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Builds the main alias of a twin ({@code twin.main_alias}) from the alias numbers reserved for the twin.
 * The generator never increments a counter and takes no lock: every number is reserved in blocks before the call
 * (see {@code TwinAliasService.defineMainAliases}), so it only assembles strings.
 * <p>
 * The result is written to {@code twin.main_alias}. When the value is not equal to any of the reserved system
 * aliases, it is additionally stored in {@code twin_alias} as an extra row of type {@link TwinAliasType#M}.
 */
@FeaturerType(id = FeaturerTwins.TYPE_64,
        name = "AliasGenerator",
        description = "Builds the main alias of a twin from the alias numbers reserved for it")
@Slf4j
public abstract class AliasGenerator extends FeaturerTwins {

    /**
     * Called once at twin creation, before the twin INSERT.
     *
     * @param params parameters stored on the twin class ({@code twin_class.alias_generator_params})
     * @param ctx    the twin, its class and the alias numbers already reserved for it
     * @return the main alias, or null when the twin gets no main alias
     */
    public GeneratedAlias onCreate(HashMap<String, String> params, AliasContext ctx) throws ServiceException {
        Properties properties = extractProperties(params);
        log.info("Running featurer[{}].onCreate with params: {}", this.getClass().getSimpleName(), properties);
        return onCreate(properties, ctx);
    }

    protected abstract GeneratedAlias onCreate(Properties properties, AliasContext ctx) throws ServiceException;

    // Declared for the class / alias space change flows (TwinUpdateClassService), not called by the core yet.
    public abstract GeneratedAlias onClassChange(Properties properties, AliasContext ctx) throws ServiceException;

    public abstract GeneratedAlias onSpaceChange(Properties properties, AliasContext ctx) throws ServiceException;

    /**
     * @param value       the main alias
     * @param counterType type of the reserved alias the value is built from (its number is stored as the counter of
     *                    the M row), or null when the value does not derive from any reserved alias
     */
    public record GeneratedAlias(String value, TwinAliasType counterType) {
    }

    /**
     * @param number number allocated by the counter
     * @param value  system alias value ({@code upper(key) + '-' + type + number})
     */
    public record ReservedAlias(long number, String value) {
    }

    /**
     * @param twin      the twin being created (not saved yet)
     * @param twinClass twin class with the generator parameters
     * @param allocated system aliases reserved for the twin by type (D/C/B, plus S when the twin is inside an alias space)
     */
    public record AliasContext(TwinEntity twin, TwinClassEntity twinClass, Map<TwinAliasType, ReservedAlias> allocated) {
    }
}
