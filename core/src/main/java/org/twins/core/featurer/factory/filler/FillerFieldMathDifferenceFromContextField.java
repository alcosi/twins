package org.twins.core.featurer.factory.filler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.BigDecimalUtil;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamUUID;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.factory.FactoryItem;
import org.twins.core.domain.twinoperation.TwinCreate;
import org.twins.core.domain.twinoperation.TwinUpdate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.factory.lookuper.FieldLookuperNearest;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueText;
import org.twins.core.featurer.params.FeaturerParamStringTwinsFactoryFieldLookuper;
import org.twins.core.featurer.params.FeaturerParamUUIDTwinsTwinClassFieldId;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.math.BigDecimal;
import java.util.Properties;
import java.util.UUID;

@Component
@Featurer(id = FeaturerTwins.ID_2321,
        name = "Field math difference from context field",
        description = "")
@Slf4j
@RequiredArgsConstructor
public class FillerFieldMathDifferenceFromContextField extends FillerFieldLookup {
    @FeaturerParam(name = "Minuend twin class field id", description = "", order = 1)
    public static final FeaturerParamUUID minuendTwinClassFieldId = new FeaturerParamUUIDTwinsTwinClassFieldId("minuendTwinClassFieldId");
    @FeaturerParam(name = "Subtrahend twin class field id", description = "Value from this field will be ", order = 2)
    public static final FeaturerParamUUID subtrahendTwinClassFieldId = new FeaturerParamUUIDTwinsTwinClassFieldId("subtrahendTwinClassFieldId");
    @FeaturerParam(name = "Allow negative result", description = "", order = 3)
    public static final FeaturerParamBoolean allowNegativeResult = new FeaturerParamBoolean("allowNegativeResult");

    /**
     * A service for handling operations related to twin entities.
     * The TwinService is lazily initialized,
     * meaning its instantiation is deferred until it is necessary during runtime.
     * This behavior helps improve application startup time and resource utilization.
     */
    @Lazy
    private final TwinService twinService;

    @Lazy
    private final TwinClassFieldService twinClassFieldService;

    @FeaturerParam(name = "Field lookuper", description = "Source of the field value", order = 99, optional = true, defaultValue = "fromContextFieldsAndContextTwinDbFields")
    public static final FeaturerParamStringTwinsFactoryFieldLookuper fieldLookuperParam = new FeaturerParamStringTwinsFactoryFieldLookuper("fieldLookuper");

    @FeaturerParam(name = "Minuend field lookuper", description = "Source of the minuend current value on the twin-update path: operation fields first, persisted twin db fields fallback; the REST-update stub is never wrapped", order = 98, optional = true, defaultValue = "fromItemOutputFieldsAndDbTwinFields")
    public static final FeaturerParamStringTwinsFactoryFieldLookuper minuendLookuperParam = new FeaturerParamStringTwinsFactoryFieldLookuper("minuendLookuper");

    @Override
    protected FieldLookuperNearest lookuper(Properties properties) throws ServiceException {
        return fieldLookupers.getNearestByType(fieldLookuperParam.extract(properties));
    }

    /** Minuend current-value source on the twin-update path — its own param, independent of the subtrahend's fieldLookuper (doc backlog/152 §4, twins-wr V1.4.393.06 relies on this default). */
    protected FieldLookuperNearest minuendLookuper(Properties properties) throws ServiceException {
        return fieldLookupers.getNearestByType(minuendLookuperParam.extract(properties));
    }

    @Override
    protected UUID lookupFieldId(Properties properties) throws ServiceException {
        return subtrahendTwinClassFieldId.extract(properties);
    }

    /**
     * Determines the subtraction result of two field values (minuend and subtrahend), checks
     * constraints like non-negative results if required, and updates the factory output field with
     * the resulting value.
     *
     * @param properties Configuration properties that provide additional parameters for the operation.
     *                   These properties include information such as field identifiers and allowable constraints.
     * @param factoryItem The factory item containing context and output data, which will be modified based on the operation logic.
     * @throws ServiceException If an error occurs during field value extraction, type conversion, or constraint validation.
     */
    @Override
    public void fill(Properties properties, FactoryItem factoryItem, TwinEntity templateTwin, FieldValue subtrahendFieldValue) throws ServiceException {
        subtrahendFieldValue.assertIsDefined(subtrahendFieldValue.getTwinClassField().logNormal() + " is not present in context fields and in context twins");
        UUID paramSubtrahendTwinClassFieldId = subtrahendTwinClassFieldId.extract(properties);
        UUID paramMinuendTwinClassFieldId = minuendTwinClassFieldId.extract(properties);
        if (!(subtrahendFieldValue instanceof FieldValueText)) {
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "subtrahendTwinClassField[" + paramSubtrahendTwinClassFieldId + "] is not instance of text field and can not be converted to number");
        }

        FieldValue minuendFieldValue = factoryItem.getOutput().getField(paramMinuendTwinClassFieldId);
        if (minuendFieldValue == null && factoryItem.getOutput() instanceof TwinCreate)
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "Factory item is under creation and has no created field[" + paramMinuendTwinClassFieldId + "]");
        if (factoryItem.getOutput() instanceof TwinUpdate) { //current value: minuendLookuper — operation fields first, persisted twin db fields fallback — never the REST-update stub (doc backlog/152 §4)
            minuendFieldValue = minuendLookuper(properties).lookupFieldValueOrNull(factoryItem, twinClassFieldService.findEntitySafe(paramMinuendTwinClassFieldId));
        }
        if (minuendFieldValue == null)
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "minuendTwinClassField[" + paramMinuendTwinClassFieldId + "] can not be detected");

        if (minuendFieldValue instanceof FieldValueText minuedFieldValueText) {
            BigDecimal subtrahendNumber = new BigDecimal(((FieldValueText) subtrahendFieldValue).getValue());
            BigDecimal minuendNumber = new BigDecimal(minuedFieldValueText.getValue());
            log.trace("minuendNumber: {} and subtrahendNumber {}", minuendNumber, subtrahendNumber);
            BigDecimal difference = minuendNumber.subtract(subtrahendNumber);
            log.trace("difference = {}", difference);
            if (!allowNegativeResult.extract(properties) && difference.compareTo(BigDecimal.ZERO) < 0) {
                log.warn("Negative result detected, skipping difference");
                throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "negative difference result");
            }
            // clone: minuend may be the dbTwin fieldValuesKit entry; in-place setValue would make
            // dropUnchangedFields see identical old/new and silently drop the write
            FieldValueText result = (FieldValueText) minuedFieldValueText.clone();
            factoryItem.getOutput().addField(result.setValue(BigDecimalUtil.getProcessedString(difference)));
        } else {
            log.warn("Incorrect result detected, skipping difference");
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "minuendTwinClassField[" + paramMinuendTwinClassFieldId + "] is not instance of text field and can not be converted to number");
        }
    }
}
