package org.twins.core.featurer.twin.validator;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamUUIDSet;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.params.FeaturerParamUUIDSetTwinsClassId;

import java.util.Collection;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_1625,
        name = "Twin instance of class",
        description = "Validates that the twin itself belongs to one of the given twin classes")
public class TwinValidatorTwinInstanceOfClass extends TwinValidator {
    @FeaturerParam(name = "Class ids", description = "", order = 1)
    public static final FeaturerParamUUIDSet classIds = new FeaturerParamUUIDSetTwinsClassId("classIds");

    @Override
    protected CollectionValidationResult isValid(Properties properties, Collection<TwinEntity> twinEntityCollection, boolean invert) throws ServiceException {
        Set<UUID> classIdSet = classIds.extract(properties);
        var result = new CollectionValidationResult();
        for (var twinEntity : twinEntityCollection) {
            boolean isValid = twinEntity.getTwinClassId() != null && classIdSet.contains(twinEntity.getTwinClassId());
            result.getTwinsResults().put(twinEntity.getId(), buildResult(
                    isValid,
                    invert,
                    twinEntity.logShort() + " is not an instance of twin classes[" + StringUtils.join(classIdSet, ",") + "]",
                    twinEntity.logShort() + " is an instance of twin classes[" + StringUtils.join(classIdSet, ",") + "]"));
        }
        return result;
    }
}
