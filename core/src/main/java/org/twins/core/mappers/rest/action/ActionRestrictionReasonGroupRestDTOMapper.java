package org.twins.core.mappers.rest.action;

import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.dao.action.ActionRestrictionReasonEntity;
import org.twins.core.domain.GroupResult;
import org.twins.core.dto.rest.action.ActionRestrictionReasonGroupDTOv1;
import org.twins.core.enums.sort.ActionRestrictionReasonGroupField;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.ActionRestrictionReasonMode;

import java.util.Collection;

@Component
@MapperModeBinding(modes = ActionRestrictionReasonMode.class)
public class ActionRestrictionReasonGroupRestDTOMapper extends RestSimpleDTOMapper<GroupResult<ActionRestrictionReasonEntity, ActionRestrictionReasonGroupField>, ActionRestrictionReasonGroupDTOv1> {

    @Override
    public void map(GroupResult<ActionRestrictionReasonEntity, ActionRestrictionReasonGroupField> src, ActionRestrictionReasonGroupDTOv1 dst, MapperContext mapperContext) {
        var entity = src.getEntity();
        if (entity == null) {
            dst.setCount(src.getCount());
            return;
        }
        dst
                .setType(entity.getType())
                .setCount(src.getCount());
    }

    @Override
    public void beforeCollectionConversion(Collection<GroupResult<ActionRestrictionReasonEntity, ActionRestrictionReasonGroupField>> srcCollection, MapperContext mapperContext) {
        // no related objects to load — group field is a plain scalar (type)
    }
}
