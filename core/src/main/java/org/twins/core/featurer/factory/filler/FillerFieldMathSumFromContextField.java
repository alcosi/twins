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
@Featurer(id = FeaturerTwins.ID_2339,
        name = "Field math sum from context field",
        description = "")
@Slf4j
@RequiredArgsConstructor
public class FillerFieldMathSumFromContextField extends FillerFieldLookup {
    @FeaturerParam(name = "Addend twin class field id", description = "", order = 1)
    public static final FeaturerParamUUID addendTwinClassFieldId = new FeaturerParamUUIDTwinsTwinClassFieldId("addendTwinClassFieldId");
    @FeaturerParam(name = "Augend twin class field id", description = "", order = 2)
    public static final FeaturerParamUUID augendTwinClassFieldId = new FeaturerParamUUIDTwinsTwinClassFieldId("augendTwinClassFieldId");
    @FeaturerParam(name = "Allow negative result", description = "", order = 3)
    public static final FeaturerParamBoolean allowNegativeResult = new FeaturerParamBoolean("allowNegativeResult");

    @Lazy
    private final TwinService twinService;

    @Lazy
    private final TwinClassFieldService twinClassFieldService;

    @FeaturerParam(name = "Field lookuper", description = "Source of the field value", order = 99, optional = true, defaultValue = "fromContextFieldsAndContextTwinDbFields")
    public static final FeaturerParamStringTwinsFactoryFieldLookuper fieldLookuperParam = new FeaturerParamStringTwinsFactoryFieldLookuper("fieldLookuper");

    @FeaturerParam(name = "Augend field lookuper", description = "Source of the augend current value on the twin-update path: operation fields first, persisted twin db fields fallback; the REST-update stub is never wrapped", order = 98, optional = true, defaultValue = "fromItemOutputFieldsAndDbTwinFields")
    public static final FeaturerParamStringTwinsFactoryFieldLookuper augendLookuperParam = new FeaturerParamStringTwinsFactoryFieldLookuper("augendLookuper");

    @Override
    protected FieldLookuperNearest lookuper(Properties properties) throws ServiceException {
        return fieldLookupers.getNearestByType(fieldLookuperParam.extract(properties));
    }

    /** Augend current-value source on the twin-update path — its own param, independent of the addend's fieldLookuper (doc backlog/152 §4). */
    protected FieldLookuperNearest augendLookuper(Properties properties) throws ServiceException {
        return fieldLookupers.getNearestByType(augendLookuperParam.extract(properties));
    }

    @Override
    protected UUID lookupFieldId(Properties properties) throws ServiceException {
        return addendTwinClassFieldId.extract(properties);
    }

    @Override
    public void fill(Properties properties, FactoryItem factoryItem, TwinEntity templateTwin, FieldValue addendFieldValue) throws ServiceException {
        addendFieldValue.assertIsDefined(addendFieldValue.getTwinClassField().logNormal() + " is not present in context fields and in context twins");
        UUID paramAddendTwinClassFieldId = addendTwinClassFieldId.extract(properties);
        UUID paramAugendTwinClassFieldId = augendTwinClassFieldId.extract(properties);
        if (!(addendFieldValue instanceof FieldValueText)) {
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "addendTwinClassField[" + paramAddendTwinClassFieldId + "] is not instance of text field and can not be converted to number");
        }

        FieldValue augendFieldValue = factoryItem.getOutput().getField(paramAugendTwinClassFieldId);
        if (augendFieldValue == null && factoryItem.getOutput() instanceof TwinCreate)
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "Factory item is under creation and has no created field[" + paramAugendTwinClassFieldId + "]");
        if (factoryItem.getOutput() instanceof TwinUpdate) { //current value: augendLookuper — operation fields first, persisted twin db fields fallback — never the REST-update stub (doc backlog/152 §4)
            augendFieldValue = augendLookuper(properties).lookupFieldValueOrNull(factoryItem, twinClassFieldService.findEntitySafe(paramAugendTwinClassFieldId));
        }
        if (augendFieldValue == null)
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "augendTwinClassField[" + paramAugendTwinClassFieldId + "] can not be detected");

        if (augendFieldValue instanceof FieldValueText augendFieldValueText) {
            BigDecimal addendNumber = new BigDecimal(((FieldValueText) addendFieldValue).getValue());
            BigDecimal augendNumber = new BigDecimal(augendFieldValueText.getValue() == null ? "0" : augendFieldValueText.getValue());
            log.trace("augendNumber: {} and addendNumber {}", augendNumber, addendNumber);
            BigDecimal sum = augendNumber.add(addendNumber);
            log.trace("sum = {}", sum);
            if (!allowNegativeResult.extract(properties) && sum.compareTo(BigDecimal.ZERO) < 0) {
                log.warn("Negative result detected, skipping sum");
                throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "negative sum result");
            }
            // clone: augend may be the dbTwin fieldValuesKit entry; in-place setValue would make
            // dropUnchangedFields see identical old/new and silently drop the write
            FieldValueText result = (FieldValueText) augendFieldValueText.clone();
            factoryItem.getOutput().addField(result.setValue(BigDecimalUtil.getProcessedString(sum)));
        } else {
            log.warn("Incorrect result detected, skipping sum");
            throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "augendTwinClassField[" + paramAugendTwinClassFieldId + "] is not instance of text field and can not be converted to number");
        }
    }
}
