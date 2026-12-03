package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.MapUtils;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.twin.TwinGroupDTOv1;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.featurer.fieldtyper.value.FieldValueLink;
import org.twins.core.featurer.fieldtyper.value.FieldValueSelect;
import org.twins.core.featurer.fieldtyper.value.FieldValueUser;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.EntityRef;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.*;
import org.twins.core.mappers.rest.system.EntityRefRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;

import java.util.*;

@Component
@RequiredArgsConstructor
public class TwinGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinEntity, UUID>, TwinGroupDTOv1> {
    @MapperModePointerBinding(modes = {UserMode.Twin2UserMode.class, UserMode.TwinField2UserMode.class})
    private final UserRestDTOMapper userDTOMapper;

    @MapperModePointerBinding(modes = {TwinClassMode.Twin2TwinClassMode.class})
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;

    @MapperModePointerBinding(modes = {StatusMode.Twin2StatusMode.class})
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper;

    @MapperModePointerBinding(modes = {TwinMode.class, RelationTwinMode.TwinByFieldMode.class})
    private final TwinBaseRestDTOMapper twinBaseRestDTOMapper;

    // the field-value show modes are consumed by postponeGroupedValueRefs gates (not by this mapper itself)
    @MapperModePointerBinding(modes = {DataListOptionMode.TwinField2DataListOptionMode.class})
    private final EntityRefRestDTOMapper entityRefRestDTOMapper;

    private final TwinService twinService;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public void map(GroupResult<TwinEntity, UUID> src, TwinGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        TwinEntity entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        Set<UUID> groupFields = src.getGroupFields();
        if (groupFields != null) {
            if (groupFields.contains(SystemIds.TwinClassField.Base.TWIN_CLASS_ID))
                dst.setTwinClassId(entity.getTwinClassId());
            if (groupFields.contains(SystemIds.TwinClassField.Base.STATUS_ID))
                dst.setTwinStatusId(entity.getTwinStatusId());
            if (groupFields.contains(SystemIds.TwinClassField.Base.OWNER_USER_ID))
                dst.setOwnerUserId(entity.getOwnerUserId());
            if (groupFields.contains(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID))
                dst.setAssignerUserId(entity.getAssignerUserId());
            if (groupFields.contains(SystemIds.TwinClassField.Base.CREATOR_USER_ID))
                dst.setCreatedByUserId(entity.getCreatedByUserId());
            if (groupFields.contains(SystemIds.TwinClassField.Base.HEAD_ID))
                dst.setHeadTwinId(entity.getHeadTwinId());
        }
        // dynamic twin class field grouping — values come straight from the group expressions,
        // one entry per dynamic group field
        if (MapUtils.isNotEmpty(entity.getGroupedFieldValues()))
            dst.setGroupedFieldValues(entity.getGroupedFieldValues());
        dst.setCount(src.getCount());

        if (needLoad(mapperContext, StatusMode.Twin2StatusMode.HIDE, src, SystemIds.TwinClassField.Base.STATUS_ID)) {
            twinService.loadStatus(entity);
            twinStatusRestDTOMapper.postpone(entity.getTwinStatus(), mapperContext.forkOnPoint(StatusMode.Twin2StatusMode.SHORT));
        }
        if (needLoad(mapperContext, TwinClassMode.Twin2TwinClassMode.HIDE, src, SystemIds.TwinClassField.Base.TWIN_CLASS_ID)) {
            twinService.loadClass(entity);
            twinClassRestDTOMapper.postpone(entity.getTwinClass(), mapperContext.forkOnPoint(TwinClassMode.Twin2TwinClassMode.SHORT));
        }
        if (needLoad(mapperContext, TwinMode.HIDE, src, SystemIds.TwinClassField.Base.HEAD_ID)) {
            twinService.loadHead(entity);
            twinBaseRestDTOMapper.postpone(entity.getHeadTwin(), mapperContext);
        }
        if (needLoad(mapperContext, UserMode.Twin2UserMode.HIDE, src, SystemIds.TwinClassField.Base.OWNER_USER_ID, SystemIds.TwinClassField.Base.CREATOR_USER_ID, SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID)) {
            twinService.loadUser(entity);
            userDTOMapper.convertOrPostpone(entity.getOwnerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(entity.getCreatedByUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(entity.getAssignerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
        }
        // refs are postponed per item here — the single branch of the load pattern
        postponeGroupedValueRefs(src, mapperContext);
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<TwinEntity, UUID>> srcCollection, MapperContext mapperContext) throws Exception {
        var entities = srcCollection.stream().map(GroupResult::getEntity).toList();
        var someCount = srcCollection.iterator().next();
        if (needLoad(mapperContext, StatusMode.Twin2StatusMode.HIDE, someCount, SystemIds.TwinClassField.Base.STATUS_ID))
            twinService.loadStatus(entities);
        if (needLoad(mapperContext, TwinClassMode.Twin2TwinClassMode.HIDE, someCount, SystemIds.TwinClassField.Base.TWIN_CLASS_ID))
            twinService.loadClass(entities);
        if (needLoad(mapperContext, TwinMode.HIDE, someCount, SystemIds.TwinClassField.Base.HEAD_ID))
            twinService.loadHead(entities);
        if (needLoad(mapperContext, UserMode.Twin2UserMode.HIDE, someCount, SystemIds.TwinClassField.Base.OWNER_USER_ID, SystemIds.TwinClassField.Base.CREATOR_USER_ID, SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID))
            twinService.loadUser(entities);
        loadGroupedValueFields(srcCollection);
    }

    /**
     * Bulk branch of the load pattern: pre-loads the twin class fields of every dynamic group value in one
     * query (REQUEST-cached), so the per-item postponeGroupedValueRefs from map() re-reads them from the
     * cache instead of hitting the database for each group.
     */
    private void loadGroupedValueFields(Collection<GroupResult<TwinEntity, UUID>> srcCollection) throws ServiceException {
        Set<UUID> fieldIds = new HashSet<>();
        for (GroupResult<TwinEntity, UUID> groupResult : srcCollection)
            if (groupResult.getEntity() != null && MapUtils.isNotEmpty(groupResult.getEntity().getGroupedFieldValues()))
                fieldIds.addAll(groupResult.getEntity().getGroupedFieldValues().keySet());
        if (!fieldIds.isEmpty())
            twinClassFieldService.findEntitiesSafe(fieldIds);
    }

    /**
     * Postpones an EntityRef for every entity-referencing dynamic group value (data list option, user,
     * linked twin). Refs are bulk-resolved by EntityRefRestDTOMapper on the relatedObjects drain phase
     * into dataListsOptionMap / userMap / twinMap — the same mechanism featurer param entity refs use
     * (FeaturerParametrizedRestDTOMapper). The value entity class is derived from the field typer's value
     * type (groupedValueEntityClass); plain scalar group values (text/number/boolean/timestamp) get no ref.
     * A ref is skipped when the client hid the corresponding related objects via show modes
     * (showTwinField2DataListOptionMode=HIDE / showTwinField2UserMode=HIDE / showTwinByFieldMode=WHITE —
     * the defaults), so related objects are loaded only on explicit request.
     */
    private void postponeGroupedValueRefs(GroupResult<TwinEntity, UUID> src, MapperContext mapperContext) throws ServiceException {
        TwinEntity entity = src.getEntity();
        if (entity == null || MapUtils.isEmpty(entity.getGroupedFieldValues()))
            return;
        Set<UUID> fieldIds = entity.getGroupedFieldValues().keySet();
        //REQUEST-cached (pre-loaded in bulk by loadGroupedValueFields), no query per group
        Kit<TwinClassFieldEntity, UUID> fields = twinClassFieldService.findEntitiesSafe(fieldIds);
        Map<UUID, Class<?>> valueEntityClassByFieldId = new HashMap<>(fieldIds.size());
        for (TwinClassFieldEntity field : fields.getCollection()) {
            Class<?> valueEntityClass = groupedValueEntityClass(twinClassFieldService.fieldValueType(field));
            if (valueEntityClass != null && isGroupedValueRefEnabled(valueEntityClass, mapperContext))
                valueEntityClassByFieldId.put(field.getId(), valueEntityClass);
        }
        if (valueEntityClassByFieldId.isEmpty())
            return;
        for (Map.Entry<UUID, Object> groupedValue : entity.getGroupedFieldValues().entrySet()) {
            Class<?> valueEntityClass = valueEntityClassByFieldId.get(groupedValue.getKey());
            if (valueEntityClass != null && groupedValue.getValue() instanceof UUID valueId)
                entityRefRestDTOMapper.postpone(new EntityRef(valueEntityClass, valueId), mapperContext);
        }
    }

    /**
     * Reference value types whose group value is an entity id: select -> data list option, user -> user,
     * link -> linked twin. Only countable reference storages map here (datalist/user/link) — fields of
     * other value types never appear in group results (their storage is either scalar or not countable).
     */
    private static Class<?> groupedValueEntityClass(Class<? extends FieldValue> valueType) {
        if (valueType == FieldValueSelect.class)
            return DataListOptionEntity.class;
        if (valueType == FieldValueUser.class)
            return UserEntity.class;
        if (valueType == FieldValueLink.class)
            return TwinEntity.class;
        return null;
    }

    private static boolean isGroupedValueRefEnabled(Class<?> valueEntityClass, MapperContext mapperContext) {
        if (valueEntityClass == DataListOptionEntity.class)
            return mapperContext.hasModeButNot(DataListOptionMode.TwinField2DataListOptionMode.HIDE);
        if (valueEntityClass == UserEntity.class)
            return mapperContext.hasModeButNot(UserMode.TwinField2UserMode.HIDE);
        if (valueEntityClass == TwinEntity.class)
            return mapperContext.hasModeButNot(RelationTwinMode.TwinByFieldMode.WHITE);
        return true;
    }
}
