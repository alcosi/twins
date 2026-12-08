package org.twins.core.featurer.stringifier;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.FeaturerTwins;

import java.util.*;

@Component
@Featurer(id = FeaturerTwins.ID_6302,
        name = "Name",
        description = "Twin name")
public class StringifierName extends Stringifier {

    @Override
    protected Map<UUID, String> stringify(Properties properties, Collection<TwinEntity> twins) throws ServiceException {
        Map<UUID, String> result = new HashMap<>(twins.size());
        for (TwinEntity twin : twins) {
            result.put(twin.getId(), twin.getName());
        }
        return result;
    }
}
