package org.twins.face.mappers.rest.widget.wt003;

import lombok.RequiredArgsConstructor;
import org.cambium.common.util.StringUtils;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.domain.face.PointedFace;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.face.FaceWidgetRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.ResourceMode;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.core.mappers.rest.twinpointer.TwinPointerRestDTOMapper;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.resource.ResourceService;
import org.twins.face.dao.widget.wt003.FaceWT003Entity;
import org.twins.face.dto.rest.widget.wt003.FaceWT003DTOv1;
import org.twins.face.service.widget.FaceWT003Service;

import java.util.Collection;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class FaceWT003RestDTOMapper extends RestSimpleDTOMapper<PointedFace<FaceWT003Entity>, FaceWT003DTOv1> {

    protected final FaceWidgetRestDTOMapper<FaceWT003Entity> faceWidgetRestDTOMapper;
    private final I18nService i18nService;
    private final ResourceService resourceService;
    private final FaceWT003Service faceWT003Service;
    @MapperModePointerBinding(modes = ResourceMode.FaceVariant2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT003Modes.FaceWT0032SubstitutionFromTwinPointerMode.class)
    private final TwinPointerRestDTOMapper twinPointerRestDTOMapper;
    @MapperModePointerBinding(modes = {FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.class, FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.class})
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;

    @Override
    public void map(PointedFace<FaceWT003Entity> src, FaceWT003DTOv1 dst, MapperContext mapperContext) throws Exception {
        FaceWT003Entity config = src.getConfig();
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        faceWT003Service.loadIconResources(config);
        faceWT003Service.loadSubstitutionFields(config);

        Map<String, String> titleContext = faceWT003Service.createSubstitutionMap(
                config.getSubstitutionFromTwinPointerId(),
                config.getSubstitutionTitleField()
        );
        Map<String, String> messageContext = faceWT003Service.createSubstitutionMap(
                config.getSubstitutionFromTwinPointerId(),
                config.getSubstitutionMessageField()
        );

        dst
                .setLevel(config.getLevel())
                .setTitle(i18nService.translateToLocale(config.getTitleI18nId(), titleContext)) //todo think over batch
                .setMessage(i18nService.translateToLocale(config.getMessageI18nId(), messageContext))
                .setIcon(resourceService.getResourceUri(config.getIconResource()))
                .setStyleClasses(StringUtils.splitToSet(config.getStyleClasses(), " "));
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst
                    .setIconResourceId(config.getIconResourceId())
                    .setSubstitutionFromTwinPointerId(config.getSubstitutionFromTwinPointerId())
                    .setTitleSubstitutionTwinClassFieldId(config.getTitleSubstitutionTwinClassFieldId())
                    .setMessageSubstitutionTwinClassFieldId(config.getMessageSubstitutionTwinClassFieldId());
            if (mapperContext.hasModeButNot(ResourceMode.FaceVariant2ResourceMode.HIDE)) {
                // icon resources and substitution fields are already loaded above (mapped in every mode)
                resourceRestDTOMapper.postpone(config.getIconResource(), mapperContext.forkOnPoint(ResourceMode.FaceVariant2ResourceMode.SHORT));
            }
            if (mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032SubstitutionFromTwinPointerMode.HIDE)) {
                faceWT003Service.loadSubstitutionFromTwinPointers(config);
                twinPointerRestDTOMapper.postpone(config.getSubstitutionFromTwinPointer(), mapperContext.forkOnPoint(FaceWT003Modes.FaceWT0032SubstitutionFromTwinPointerMode.SHORT));
            }
            if (mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.HIDE))
                twinClassFieldRestDTOMapper.postpone(config.getSubstitutionTitleField(), mapperContext.forkOnPoint(FaceWT003Modes.FaceWT0032TitleSubstitutionTwinClassFieldMode.SHORT));
            if (mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.HIDE))
                twinClassFieldRestDTOMapper.postpone(config.getSubstitutionMessageField(), mapperContext.forkOnPoint(FaceWT003Modes.FaceWT0032MessageSubstitutionTwinClassFieldMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<PointedFace<FaceWT003Entity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(srcCollection, mapperContext);
        var configs = srcCollection.stream().map(PointedFace::getConfig).toList();
        faceWT003Service.loadIconResources(configs);
        faceWT003Service.loadSubstitutionFields(configs);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(FaceWT003Modes.FaceWT0032SubstitutionFromTwinPointerMode.HIDE))
            faceWT003Service.loadSubstitutionFromTwinPointers(configs);
    }
}
