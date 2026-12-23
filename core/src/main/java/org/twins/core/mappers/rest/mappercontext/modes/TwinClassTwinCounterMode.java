package org.twins.core.mappers.rest.mappercontext.modes;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.experimental.FieldNameConstants;
import org.twins.core.controller.rest.annotation.ProtectedBy;
import org.twins.core.mappers.rest.mappercontext.MapperMode;
import org.twins.core.service.permission.Permissions;

@Getter
@AllArgsConstructor
@FieldNameConstants(onlyExplicitlyIncluded = true)
public enum TwinClassTwinCounterMode implements MapperMode {
    @FieldNameConstants.Include HIDE(0),
    @ProtectedBy(Permissions.TWIN_CLASS_MANAGE)
    @FieldNameConstants.Include SHOW(1);

    final int priority;
}
