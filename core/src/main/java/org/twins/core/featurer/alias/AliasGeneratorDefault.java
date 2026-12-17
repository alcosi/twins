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
 * Main alias = the first suitable system alias of the twin by owner type:
 * DOMAIN -> S, C, D; DOMAIN_BUSINESS_ACCOUNT -> K, B, C; DOMAIN_USER -> T, D.
 * Copies the chosen system alias, so no extra M row is created.
 */
@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6401,
        name = "Default",
        description = "Main alias = the first suitable system alias by owner type: DOMAIN -> S, C, D; DOMAIN_BUSINESS_ACCOUNT -> K, B, C; DOMAIN_USER -> T, D")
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
     * Alias types in order of preference for the main alias of the owner type. Space types (S/K/T) come first but
     * are only present when a space counter was reserved for the twin.
     */
    public static List<TwinAliasType> preference(OwnerType ownerType) {
        return switch (ownerType) {
            case DOMAIN -> List.of(TwinAliasType.S, TwinAliasType.C, TwinAliasType.D);
            case DOMAIN_BUSINESS_ACCOUNT -> List.of(TwinAliasType.K, TwinAliasType.B, TwinAliasType.C);
            case DOMAIN_USER -> List.of(TwinAliasType.T, TwinAliasType.D);
            default -> List.of();
        };
    }
}
