package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.JsonUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.value.*;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.*;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinlink.TwinLinkService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.StringJoiner;


@Component
@RequiredArgsConstructor
public class TwinFieldValueRestDTOMapperV2 extends RestSimpleDTOMapper<FieldValue, FieldValueText> {
    @MapperModePointerBinding(modes = DataListOptionMode.TwinField2DataListOptionMode.class)
    private final DataListOptionRestDTOMapper dataListOptionRestDTOMapper;

    @MapperModePointerBinding(modes = UserMode.TwinField2UserMode.class)
    private final UserRestDTOMapper userRestDTOMapper;

    @MapperModePointerBinding(modes = StatusMode.TwinField2StatusMode.class)
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper;

    @Lazy
    @MapperModePointerBinding(modes = TwinClassMode.TwinField2TwinClassMode.class)
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;

    @MapperModePointerBinding(modes = RelationTwinMode.TwinByFieldMode.class)
    private final TwinBaseRestDTOMapper twinBaseRestDTOMapper;

    private final TwinLinkService twinLinkService;
    @Lazy
    private final TwinService twinService;

    @Override
    public FieldValueText convert(FieldValue src, MapperContext mapperContext) throws Exception {
        FieldValueText dst = new FieldValueText(src.getTwinClassField());
        if (src.isEmpty()) {
            dst.setValue("");
        } else if (src instanceof FieldValueText text) {
            dst.setValue(text.getValue());
        } else if (src instanceof FieldValueColorHEX color) {
            dst.setValue(color.getValue());
        } else if (src instanceof FieldValueDate date) {
            dst.setValue(date.getDateStr());
        } else if (src instanceof FieldValueId id) {
            dst.setValue(id.getValue().toString());
        } else if (src instanceof FieldValueInvisible) {
            dst.setValue("");
        } else if (src instanceof FieldValueAttachment) {
            dst.setValue("");
        } else if (src instanceof FieldValueBase64 fieldValueBase64) {
            if (fieldValueBase64.getName() != null && fieldValueBase64.getBase64Content() != null) {
                dst.setValue(fieldValueBase64.getBase64Content());
            } else if (fieldValueBase64.getName() != null) {
                dst.setValue(fieldValueBase64.getName());
            } else {
                dst.setValue("");
            }
        } else if (src instanceof FieldValueBoolean fieldValueBoolean) {
            dst.setValue(String.valueOf(fieldValueBoolean.getValue()));
        } else if (src instanceof FieldValueTwinClassList fieldValueTwinClassList) {
            StringJoiner stringJoiner = new StringJoiner(",");
            for (var classEntity : fieldValueTwinClassList.getItems()) {
                stringJoiner.add(classEntity.getId().toString());
                if (mapperContext.hasModeButNot(TwinClassMode.TwinField2TwinClassMode.HIDE)) {
                    twinClassRestDTOMapper.postpone(classEntity, mapperContext.forkOnPoint(TwinClassMode.TwinField2TwinClassMode.HIDE));
                }
            }
            dst.setValue(stringJoiner.toString());
        } else if (src instanceof FieldValueTwinClassSingle twinClass) {
            if (mapperContext.hasModeButNot(TwinClassMode.TwinField2TwinClassMode.HIDE)) {
                twinClassRestDTOMapper.postpone(twinClass.getValue(), mapperContext.forkOnPoint(TwinClassMode.TwinField2TwinClassMode.HIDE));
            }
            dst.setValue(twinClass.getValue().getId().toString());
        } else if (src instanceof FieldValueSelect select) {
            StringJoiner stringJoiner = new StringJoiner(",");
            for (DataListOptionEntity dataListOptionEntity : select.getItems()) {
                stringJoiner.add(dataListOptionEntity.getId().toString());
                if (mapperContext.hasModeButNot(DataListOptionMode.TwinField2DataListOptionMode.HIDE)) {
                    dataListOptionRestDTOMapper.postpone(dataListOptionEntity, mapperContext.forkOnPoint(DataListOptionMode.TwinField2DataListOptionMode.SHORT));
                }
            }
            dst.setValue(stringJoiner.toString());
        } else if (src instanceof FieldValueSelectSingle select) {
            if (mapperContext.hasModeButNot(DataListOptionMode.TwinField2DataListOptionMode.HIDE)) {
                dataListOptionRestDTOMapper.postpone(select.getValue(), mapperContext.forkOnPoint(DataListOptionMode.TwinField2DataListOptionMode.SHORT));
            }
            dst.setValue(select.getValue().getId().toString());
        } else if (src instanceof FieldValueUser userField) {
            StringJoiner stringJoiner = new StringJoiner(",");
            for (UserEntity userEntity : userField.getItems()) {
                stringJoiner.add(userEntity.getId().toString());
                if (mapperContext.hasModeButNot(UserMode.TwinField2UserMode.HIDE)) {
                    userRestDTOMapper.postpone(userEntity, mapperContext.forkOnPoint(UserMode.TwinField2UserMode.HIDE));
                }
            }
            dst.setValue(stringJoiner.toString());
        } else if (src instanceof FieldValueUserSingle userField) {
            if (mapperContext.hasModeButNot(UserMode.TwinField2UserMode.HIDE)) {
                userRestDTOMapper.postpone(userField.getValue(), mapperContext.forkOnPoint(UserMode.TwinField2UserMode.HIDE));
            }
            dst.setValue(userField.getValue().getId().toString());
        } else if (src instanceof FieldValueStatus statusField) {
            if (mapperContext.hasModeButNot(StatusMode.TwinField2StatusMode.HIDE)) {
                twinStatusRestDTOMapper.postpone(statusField.getValue(), mapperContext.forkOnPoint(StatusMode.TwinField2StatusMode.HIDE));
            }
            dst.setValue(statusField.getValue().getId().toString());
        } else if (src instanceof FieldValueLink link) {
            StringJoiner stringJoiner = new StringJoiner(",");
            for (TwinEntity linkedTwin : link.getItems()) { // items carry the far twins
                stringJoiner.add(linkedTwin.getId().toString());
                if (mapperContext.hasModeButNot(RelationTwinMode.TwinByFieldMode.WHITE)) {
                    twinBaseRestDTOMapper.postpone(linkedTwin, mapperContext.forkOnPoint(RelationTwinMode.TwinByFieldMode.GREEN));
                }
            }
            dst.setValue(stringJoiner.toString());
        } else if (src instanceof FieldValueLinkSingle link) {
            if (mapperContext.hasModeButNot(RelationTwinMode.TwinByFieldMode.WHITE)) {
                twinBaseRestDTOMapper.postpone(link.getValue(), mapperContext.forkOnPoint(RelationTwinMode.TwinByFieldMode.GREEN));
            }
            dst.setValue(link.getValue().getId().toString());
        } else if (src instanceof FieldValueI18n i18nField) {
            if (i18nField.isNotEmpty()) {
                String jsonStr = JsonUtils.translationsMapToJson(i18nField.getTranslations());
                if (jsonStr == null)
                    throw new ServiceException(
                            ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_TYPE_INCORRECT,
                            src.getTwinClassField().logNormal() + " can't serialize i18n");
                dst.setValue(jsonStr);
            }
        } else {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_TYPE_INCORRECT, src.getTwinClassField().easyLog(EasyLoggable.Level.NORMAL) + " unknown value type");
        }
        return dst;
    }


    @Override
    public List<FieldValueText> convertCollection(Collection<FieldValue> srcList, MapperContext mapperContext) throws Exception {
        return super.convertCollection(srcList
                .stream().filter(v -> !(v instanceof FieldValueInvisible)).toList(), mapperContext);
    }

    @Override
    public void beforeCollectionConversion(Collection<FieldValue> srcCollection, MapperContext mapperContext) throws Exception {
        List<TwinEntity> linkedTwins = null;
        for (FieldValue v : srcCollection) {
            if (v instanceof FieldValueLink valueLink) { // items carry the far twins
                if (linkedTwins == null)
                    linkedTwins = new ArrayList<>();
                linkedTwins.addAll(valueLink.getItemsOrEmpty());
            }
        }
        twinService.load(linkedTwins);
    }

    @Override
    public void map(FieldValue src, FieldValueText dst, MapperContext mapperContext) throws Exception {
        throw new ServiceException(ErrorCodeCommon.NOT_IMPLEMENTED);
    }
}
