package org.twins.core.featurer.stringifier;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.FeaturerTwins;

import java.util.*;

/**
 * Stringifies the twin main alias ({@code twin.main_alias}) — the value built by the twin class alias generator.
 * No extra loading is needed: the column always travels with the twin.
 */
@Component
@Featurer(id = FeaturerTwins.ID_6304,
        name = "MainAlias",
        description = "Twin main alias (twin.main_alias)")
public class StringifierMainAlias extends Stringifier {

    @Override
    protected Map<UUID, String> stringify(Properties properties, Collection<TwinEntity> twins) throws ServiceException {
        Map<UUID, String> result = new HashMap<>(twins.size());
        for (TwinEntity twin : twins) {
            String mainAlias = twin.getMainAlias();
            if (mainAlias != null)
                result.put(twin.getId(), mainAlias);
            // absent => null => the caller falls back to the static label
        }
        return result;
    }
}
