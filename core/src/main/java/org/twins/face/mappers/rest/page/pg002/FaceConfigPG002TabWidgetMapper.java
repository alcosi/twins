package org.twins.face.mappers.rest.page.pg002;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.face.dao.page.pg002.FacePG002TabWidgetEntity;
import org.twins.face.dto.rest.page.pg002.FaceConfigPG002TabWidgetDTOv1;
import org.twins.face.service.page.FacePG002TabWidgetService;

import java.util.Collection;


@Component
@RequiredArgsConstructor
public class FaceConfigPG002TabWidgetMapper extends RestSimpleDTOMapper<FacePG002TabWidgetEntity, FaceConfigPG002TabWidgetDTOv1> {

    @MapperModePointerBinding(modes = FacePG002Modes.FacePG002TabWidget2FaceMode.class)
    protected final FaceRestDTOMapper faceRestDTOMapper;
    protected final FacePG002TabWidgetService facePG002TabWidgetService;

    @Override
    public void map(FacePG002TabWidgetEntity src, FaceConfigPG002TabWidgetDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setWidgetFaceId(src.getWidgetFaceId())
                .setStyleClasses(StringUtils.splitToSet(src.getStyleClasses(), " "))
                .setActive(src.getActive())
                .setFacePG002TabId(src.getFacePG002TabId());

        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabWidget2FaceMode.HIDE)) {
            facePG002TabWidgetService.loadWidgetFaces(src);
            faceRestDTOMapper.postpone(src.getWidgetFace(), mapperContext.forkOnPoint(FacePG002Modes.FacePG002TabWidget2FaceMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FacePG002TabWidgetEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(FacePG002Modes.FacePG002TabWidget2FaceMode.HIDE)) {
            facePG002TabWidgetService.loadWidgetFaces(srcCollection);
        }
    }
}
