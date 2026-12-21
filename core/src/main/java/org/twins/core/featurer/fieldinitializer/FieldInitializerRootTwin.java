package org.twins.core.featurer.fieldinitializer;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptor;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;

import java.util.Properties;

@Component
@Featurer(id = FeaturerTwins.ID_5310,
        name = "Value initializer from root twin",
        description = "Initializes a single-link field with the root twin of the flow (a WT001 create form field row resolves it from its root twin pointer)")
public class FieldInitializerRootTwin extends FieldInitializer<FieldDescriptor, FieldValueLinkSingle> {

    @Override
    protected void initValue(Properties properties, TwinEntity twin, FieldValueLinkSingle value) throws ServiceException {
        // reached only from a flow that passes no root twin - there is no value this initializer could produce
        throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "no root twin in this flow for " + value.getTwinClassField().logNormal());
    }

    @Override
    protected void initValue(Properties properties, TwinEntity twin, TwinEntity rootTwinEntity, FieldValueLinkSingle value) throws ServiceException {
        if (rootTwinEntity == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "no root twin in this flow for " + value.getTwinClassField().logNormal());
        value.setValue(rootTwinEntity);
    }
}
