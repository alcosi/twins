package org.twins.face.mappers.rest.widget.wt001;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.face.dao.widget.wt001.FaceWT001ColumnEntity;
import org.twins.face.dto.rest.widget.wt001.FaceConfigWT001ColumnDTOv1;
import org.twins.face.enums.widget.FaceWT001ColumnVisibility;
import org.twins.face.service.widget.FaceWT001ColumnService;

import java.util.Collection;

/**
 * Maps a column row of a WT001 widget valid for the twin — a {@link FaceWT001ColumnEntity}, one of the rows of
 * {@code FaceWT001Config.columns}. A column row carries no request data of its own. The only load is the entity
 * relation the mapping reads (the twin class field, also added as a related object by its show mode).
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT001ColumnMapper extends RestSimpleDTOMapper<FaceWT001ColumnEntity, FaceConfigWT001ColumnDTOv1> {
    @MapperModePointerBinding(modes = FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final FaceWT001ColumnService faceWT001ColumnService;

    @Override
    public void map(FaceWT001ColumnEntity src, FaceConfigWT001ColumnDTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWT001ColumnService.loadTwinClassFields(src);
        dst
                .setId(src.getId())
                .setLabel(I18nCacheHolder.addId(src.getLabelI18nId() != null ? src.getLabelI18nId() : src.getTwinClassField().getNameI18nId()))
                .setOrder(src.getOrder())
                .setVisibility(src.getVisibility())
                .setShowByDefault(src.getVisibility() == FaceWT001ColumnVisibility.SHOW
                        || src.getVisibility() == FaceWT001ColumnVisibility.PIN)
                .setTwinClassFieldId(src.getTwinClassFieldId())
                .setDisplayMode(src.getDisplayMode())
                .setFaceWT001Id(src.getFaceWT001Id());

        if (mapperContext.hasModeButNot(FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.HIDE)) {
            twinClassFieldRestDTOMapper.postpone(src.getTwinClassField(), mapperContext.forkOnPoint(FaceWT001Modes.FaceWT001Column2TwinClassFieldMode.SHORT));
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceWT001ColumnEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWT001ColumnService.loadTwinClassFields(srcCollection);
    }
}
