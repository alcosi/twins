package org.twins.core.featurer.alias;

import lombok.extern.slf4j.Slf4j;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.featurer.FeaturerTwins;

import java.util.List;
import java.util.Properties;

/**
 * Main alias = the first suitable system alias of the twin: S (when the twin is inside an alias space),
 * then by owner type: DOMAIN -> C, D; DOMAIN_BUSINESS_ACCOUNT -> B, C; DOMAIN_USER -> D.
 * Copies the chosen system alias, so no extra M row is created.
 */
@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6401,
        name = "Default",
        description = "Main alias = the first suitable system alias: S (twin in an alias space), then DOMAIN -> C, D; DOMAIN_BUSINESS_ACCOUNT -> B, C; DOMAIN_USER -> D")
public class AliasGeneratorDefault extends AliasGenerator {

    @Override
    protected GeneratedAlias onCreate(Properties properties, AliasContext ctx) {
        return firstReserved(ctx);
    }

    @Override
    public GeneratedAlias onClassChange(Properties properties, AliasContext ctx) {
        return firstReserved(ctx);
    }

    @Override
    public GeneratedAlias onSpaceChange(Properties properties, AliasContext ctx) {
        return firstReserved(ctx);
    }

    private GeneratedAlias firstReserved(AliasContext ctx) {
        for (TwinAliasType type : preference(ctx.twinClass().getOwnerType())) {
            ReservedAlias reserved = ctx.allocated().get(type);
            if (reserved != null)
                return new GeneratedAlias(reserved.value(), type);
        }
        return null;
    }

    /**
     * Alias types in order of preference for the main alias of the owner type. S comes first for every owner
     * type, but is only present when a space counter was reserved for the twin (the twin is inside an alias
     * space; the register is one per space and the owner type does not matter).
     */
    public static List<TwinAliasType> preference(OwnerType ownerType) {
        return switch (ownerType) {
            case DOMAIN -> List.of(TwinAliasType.S, TwinAliasType.C, TwinAliasType.D);
            case DOMAIN_BUSINESS_ACCOUNT -> List.of(TwinAliasType.S, TwinAliasType.B, TwinAliasType.C);
            case DOMAIN_USER -> List.of(TwinAliasType.S, TwinAliasType.D);
            default -> List.of();
        };
    }
}
