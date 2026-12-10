package org.twins.core.featurer.stringifier;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.FeaturerType;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.FeaturerTwins;

import java.util.*;

@FeaturerType(id = FeaturerTwins.TYPE_63,
        name = "Stringifier",
        description = "Extracts a string from the given twin")
public abstract class Stringifier extends FeaturerTwins {

    /**
     * Single-twin entry point. Delegates to the batch overload - the abstract impl is
     * batch-only, so a solo call pays the same single bulk lookup a collection would.
     */
    public String stringify(TwinEntity twin, HashMap<String, String> params) throws ServiceException {
        return stringify(List.of(twin), params).get(twin.getId());
    }

    /**
     * Batch entry point - mirrors TwinValidator: the impl must bulk-load everything it
     * needs for the whole collection in one pass (e.g. one aliases query), not N+1 per twin.
     */
    public Map<UUID, String> stringify(Collection<TwinEntity> twins, HashMap<String, String> params) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, params);
        return stringify(properties, twins);
    }

    /**
     * Must be overridden with bulk loads (one query per data kind for the whole collection),
     * not per-twin queries. A twin absent from the result map means a null string
     * (the caller falls back to the static label).
     */
    protected abstract Map<UUID, String> stringify(Properties properties, Collection<TwinEntity> twins) throws ServiceException;
}
