package org.twins.core.featurer.stringifier;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.params.FeaturerParamStringTwinsAliasType;
import org.twins.core.service.twin.TwinAliasService;

import java.util.*;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6303,
        name = "Alias",
        description = "Twin alias of the given type")
@RequiredArgsConstructor
public class StringifierAlias extends Stringifier {

    @FeaturerParam(name = "Alias type")
    public static final FeaturerParamStringTwinsAliasType aliasType = new FeaturerParamStringTwinsAliasType("aliasType");

    private final TwinAliasService twinAliasService;

    @Override
    protected Map<UUID, String> stringify(Properties properties, Collection<TwinEntity> twins) throws ServiceException {
        TwinAliasType type = aliasType.extract(properties);
        if (type == TwinAliasType.M) { // the main alias rides the twin row, no alias loading needed
            Map<UUID, String> result = new HashMap<>(twins.size());
            for (TwinEntity twin : twins) {
                String mainAlias = twin.getMainAlias();
                if (mainAlias != null)
                    result.put(twin.getId(), mainAlias);
            }
            return result;
        }
        twinAliasService.loadAliases(twins); // one bulk query for the whole collection
        Map<UUID, String> result = new HashMap<>(twins.size());
        for (TwinEntity twin : twins) {
            TwinAliasEntity alias = twinAliasService.getAlias(twin, type); // non-archived only
            if (alias != null) {
                result.put(twin.getId(), alias.getAlias());
            }
            // absent => null => the caller falls back to the static label
        }
        return result;
    }
}
