package org.twins.face.mappers.rest.navbar.nb001;

import lombok.RequiredArgsConstructor;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.FaceMode;
import org.twins.core.mappers.rest.mappercontext.modes.TwinPointerValidatorRuleMode;
import org.twins.core.mappers.rest.twinpointer.TwinPointerValidatorRuleRestDTOMapper;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsEntity;
import org.twins.face.dao.navbar.nb001.FaceNB001BreadcrumbsItemEntity;
import org.twins.face.dto.rest.navbar.nb001.FaceNB001BreadcrumbsDTOv1;
import org.twins.face.service.navbar.FaceNB001BreadcrumbsService;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FaceNB001BreadcrumbsRestDTOMapper extends RestSimpleDTOMapper<FaceNB001BreadcrumbsEntity, FaceNB001BreadcrumbsDTOv1> {
    private final FaceNB001BreadcrumbsItemRestDTOMapper faceNB001BreadcrumbsItemRestDTOMapper;
    private final FaceNB001BreadcrumbsService faceNB001BreadcrumbsService;
    @MapperModePointerBinding(modes = TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.class)
    private final TwinPointerValidatorRuleRestDTOMapper twinPointerValidatorRuleRestDTOMapper;

    @Override
    public void map(FaceNB001BreadcrumbsEntity src, FaceNB001BreadcrumbsDTOv1 dst, MapperContext mapperContext) throws Exception {
        dst
                .setId(src.getId())
                .setName(src.getName())
                .setActiveMenuItemId(src.getActiveFaceNB001MenuItemId());
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED) {
            dst.setTwinPointerValidatorRuleId(src.getTwinPointerValidatorRuleId());
            if (mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE)) {
                faceNB001BreadcrumbsService.loadTwinPointerValidatorRules(src);
                twinPointerValidatorRuleRestDTOMapper.postpone(src.getTwinPointerValidatorRule(), mapperContext.forkOnPoint(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.SHORT));
            }
        }
        // configured items without twin resolution: a variant applies to many twins, the trail twins
        // are resolved only in the resolved breadcrumbs mapping (see FaceNB001RestDTOMapper)
        faceNB001BreadcrumbsService.loadBreadcrumbsItems(src);
        dst.setItems(faceNB001BreadcrumbsItemRestDTOMapper.convertCollection(configuredItemsWithNoTwin(src), mapperContext));
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceNB001BreadcrumbsEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceNB001BreadcrumbsService.loadBreadcrumbsItems(srcCollection);
        if (mapperContext.getModeOrUse(FaceMode.SHORT) == FaceMode.MANAGED
                && mapperContext.hasModeButNot(TwinPointerValidatorRuleMode.FaceVariant2TwinPointerValidatorRuleMode.HIDE))
            faceNB001BreadcrumbsService.loadTwinPointerValidatorRules(srcCollection);
    }

    private List<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>> configuredItemsWithNoTwin(FaceNB001BreadcrumbsEntity src) {
        List<Pair<FaceNB001BreadcrumbsItemEntity, TwinEntity>> pairs = new ArrayList<>();
        for (FaceNB001BreadcrumbsItemEntity item : src.getItems().getCollection()) {
            pairs.add(Pair.of(item, null));
        }
        return pairs;
    }
}
