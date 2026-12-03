package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.MapUtils;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.dto.rest.twin.TwinGroupDTOv1;
import org.twins.core.enums.consts.SystemIds;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.EntityRef;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.*;
import org.twins.core.mappers.rest.system.EntityRefRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.twin.TwinService;

import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class TwinGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<TwinEntity, TwinGroupField>, TwinGroupDTOv1> {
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

    private static final TwinGroupField STATUS_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.STATUS_ID);
    private static final TwinGroupField TWIN_CLASS_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.TWIN_CLASS_ID);
    private static final TwinGroupField HEAD_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.HEAD_ID);
    private static final TwinGroupField OWNER_USER_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.OWNER_USER_ID);
    private static final TwinGroupField CREATOR_USER_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.CREATOR_USER_ID);
    private static final TwinGroupField ASSIGNEE_USER_GROUP_FIELD = TwinGroupField.of(SystemIds.TwinClassField.Base.ASSIGNEE_USER_ID);

    @Override
    public void map(GroupResult<TwinEntity, TwinGroupField> src, TwinGroupDTOv1 dst, MapperContext mapperContext) throws Exception {
        TwinEntity entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        if (src.getGroupFields() != null) {
            Set<UUID> groupFields = src.getGroupFields().stream().map(TwinGroupField::getTwinClassFieldId).collect(Collectors.toSet());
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
        // dynamic twin class field grouping — one entry per dynamic group field; entity-referencing
        // values travel as EntityRef (wrapped at fill time), the DTO exposes their ids
        Collection<EntityRef> entityRefFields = null;
        if (MapUtils.isNotEmpty(entity.getGroupedFieldValues())) {
            Map<UUID, Object> dtoValues = new HashMap<>(entity.getGroupedFieldValues().size());

            for (Map.Entry<UUID, Object> groupedValue : entity.getGroupedFieldValues().entrySet()) {
                if (groupedValue.getValue() instanceof EntityRef ref) {
                    dtoValues.put(groupedValue.getKey(), ref.getId());
                    entityRefFields = CollectionUtils.safeAdd(entityRefFields, ref); // collect ids for postpone
                } else {
                    dtoValues.put(groupedValue.getKey(), groupedValue.getValue());
                }
            }
            dst.setGroupedFieldValues(dtoValues);
        }
        dst.setCount(src.getCount());

        if (needLoad(mapperContext, StatusMode.Twin2StatusMode.HIDE, src, STATUS_GROUP_FIELD)) {
            twinService.loadStatus(entity);
            twinStatusRestDTOMapper.postpone(entity.getTwinStatus(), mapperContext.forkOnPoint(StatusMode.Twin2StatusMode.SHORT));
        }
        if (needLoad(mapperContext, TwinClassMode.Twin2TwinClassMode.HIDE, src, TWIN_CLASS_GROUP_FIELD)) {
            twinService.loadClass(entity);
            twinClassRestDTOMapper.postpone(entity.getTwinClass(), mapperContext.forkOnPoint(TwinClassMode.Twin2TwinClassMode.SHORT));
        }
        if (needLoad(mapperContext, TwinMode.HIDE, src, HEAD_GROUP_FIELD)) {
            twinService.loadHead(entity);
            twinBaseRestDTOMapper.postpone(entity.getHeadTwin(), mapperContext);
        }
        if (needLoad(mapperContext, UserMode.Twin2UserMode.HIDE, src, OWNER_USER_GROUP_FIELD, CREATOR_USER_GROUP_FIELD, ASSIGNEE_USER_GROUP_FIELD)) {
            twinService.loadUser(entity);
            userDTOMapper.convertOrPostpone(entity.getOwnerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(entity.getCreatedByUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(entity.getAssignerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
        }
        // refs are postponed per item here — the single branch of the load pattern
        postponeGroupedValueRefs(entityRefFields, mapperContext);
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<TwinEntity, TwinGroupField>> srcCollection, MapperContext mapperContext) throws Exception {
        var entities = srcCollection.stream().map(GroupResult::getEntity).toList();
        var someCount = srcCollection.iterator().next();
        if (needLoad(mapperContext, StatusMode.Twin2StatusMode.HIDE, someCount, STATUS_GROUP_FIELD))
            twinService.loadStatus(entities);
        if (needLoad(mapperContext, TwinClassMode.Twin2TwinClassMode.HIDE, someCount, TWIN_CLASS_GROUP_FIELD))
            twinService.loadClass(entities);
        if (needLoad(mapperContext, TwinMode.HIDE, someCount, HEAD_GROUP_FIELD))
            twinService.loadHead(entities);
        if (needLoad(mapperContext, UserMode.Twin2UserMode.HIDE, someCount, OWNER_USER_GROUP_FIELD, CREATOR_USER_GROUP_FIELD, ASSIGNEE_USER_GROUP_FIELD))
            twinService.loadUser(entities);
    }

    /**
     * Postpones every entity-referencing dynamic group value (already wrapped into EntityRef at fill
     * time — see TwinSearchService#mapGroupedField). Refs are bulk-resolved by EntityRefRestDTOMapper on
     * the relatedObjects drain phase into dataListsOptionMap / userMap / twinMap — the same mechanism
     * featurer param entity refs use (FeaturerParametrizedRestDTOMapper). A ref is skipped when the
     * client hid the corresponding related objects via show modes (showTwinField2DataListOptionMode=HIDE /
     * showTwinField2UserMode=HIDE / showTwinByFieldMode=WHITE — the defaults), so related objects are
     * loaded only on explicit request.
     */
    private void postponeGroupedValueRefs(Collection<EntityRef> entityRefs, MapperContext mapperContext) {
        if (CollectionUtils.isEmpty(entityRefs))
            return;
        for (var entityRef : entityRefs)
            if (isGroupedValueRefEnabled(entityRef.getEntityClass(), mapperContext))
                entityRefRestDTOMapper.postpone(entityRef, mapperContext);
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
