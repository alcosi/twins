package org.twins.face.mappers.rest.widget.wt006;

import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.CollectionUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.face.dao.widget.wt006.FaceWT006Entity;
import org.twins.face.domain.widget.wt006.FaceWT006Config;
import org.twins.face.domain.widget.wt006.FaceWT006TwinClassField;
import org.twins.face.dto.rest.widget.wt006.FaceWT006DTOv1;

import java.util.List;

@Deprecated
@Component
@RequiredArgsConstructor
public class FaceConfigWT006Mapper extends RestSimpleDTOMapper<FaceWT006Config, FaceWT006DTOv1> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT006Entity> faceWidgetRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT006Modes.FaceWT0062TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;

    @Override
    public void map(FaceWT006Config src, FaceWT006DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        List<FaceWT006TwinClassField> fields = src.getFields();
        if (CollectionUtils.isEmpty(fields)) {
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION, "no field configured for widget");
        }
        // the deprecated v1 contract renders the first field only
        FaceWT006TwinClassField faceWT006TwinClassField = fields.getFirst();
        dst
                .setKey(faceWT006TwinClassField.getField().getKey())
                .setLabel(I18nCacheHolder.addId(faceWT006TwinClassField.getField().getNameI18nId()))
                .setTwinClassFieldId(faceWT006TwinClassField.getField().getId())
                .setEditable(faceWT006TwinClassField.isEditable());
        if (mapperContext.hasModeButNot(FaceWT006Modes.FaceWT0062TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(faceWT006TwinClassField.getField(), mapperContext.forkOnPoint(FaceWT006Modes.FaceWT0062TwinClassFieldMode.SHORT));
        }
    }
}
