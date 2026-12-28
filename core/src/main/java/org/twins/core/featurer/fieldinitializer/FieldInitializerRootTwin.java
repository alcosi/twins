package org.twins.core.featurer.fieldinitializer;

import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptor;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueLink;
import org.twins.core.featurer.fieldtyper.value.FieldValueLinkSingle;

import java.util.Properties;

@Component
@Featurer(id = FeaturerTwins.ID_5310,
        name = "Value initializer from root twin",
        description = "Initializes a link field with the root twin of the flow (a WT001 create form field row resolves it from its root twin pointer)")
public class FieldInitializerRootTwin extends FieldInitializer<FieldDescriptor, FieldValue> {

    @Override
    protected void initValue(Properties properties, TwinEntity twin, FieldValue value) throws ServiceException {
        // reached only from a flow that passes no root twin - there is no value this initializer could produce
        throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "no root twin in this flow for " + value.getTwinClassField().logNormal());
    }

    @Override
    protected void initValue(Properties properties, TwinEntity twin, TwinEntity rootTwinEntity, FieldValue value) throws ServiceException {
        if (rootTwinEntity == null)
            throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "no root twin in this flow for " + value.getTwinClassField().logNormal());
        if (value instanceof FieldValueLinkSingle linkSingle) {
            linkSingle.setValue(rootTwinEntity);
            return;
        }
        if (value instanceof FieldValueLink link) {
            link.add(rootTwinEntity);
            return;
        }
        throw new ServiceException(ErrorCodeTwins.CONFIGURATION_IS_INVALID, "root twin initializer requires a link field " + value.getTwinClassField().logNormal());
    }
}
