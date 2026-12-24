package org.twins.face.mappers.rest.widget.wt004;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.domain.face.FaceConfigRootPointed;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.attachment.AttachmentRestrictionRestDTOMapper;
import org.twins.core.mappers.rest.face.FaceConfigMapper;
import org.twins.core.mappers.rest.face.FaceConfigRootPointedRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twinclass.TwinClassFieldRestDTOMapper;
import org.twins.face.dao.widget.wt004.FaceWT004Entity;
import org.twins.face.dto.rest.widget.wt004.FaceWT004DTOv1;
import org.twins.face.service.widget.FaceWT004Service;

import java.util.Collection;


/**
 * Maps a WT004 images gallery widget resolved for the request — a pointed config ({@code FaceConfigRootPointed}), found per
 * request by {@code FaceWT004Service.findPointedFace}: the widget carries no request data of its own. The DTO is
 * a rendering DTO: it carries what the client renders, nothing of the config management. The config is rendered
 * the same way on every request; the show modes only decide which related objects are added (the pointed part
 * through the base widget mapper, the images twin class field and the attachment restriction here). Nothing
 * request-dependent is evaluated here; the only loads are the entity relations the mapping reads.
 */
@Component
@RequiredArgsConstructor
public class FaceConfigWT004Mapper extends FaceConfigMapper<FaceConfigRootPointed<FaceWT004Entity>, FaceWT004DTOv1, FaceWT004Entity> {
    protected final FaceConfigRootPointedRestDTOMapper<FaceWT004Entity> faceWidgetRestDTOMapper;
    @MapperModePointerBinding(modes = FaceWT004Modes.FaceWT0042TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;
    private final FaceWT004Service faceWT004Service;
    @MapperModePointerBinding(modes = FaceWT004Modes.FaceWT0042AttachmentRestrictionMode.class)
    private final AttachmentRestrictionRestDTOMapper attachmentRestrictionRestDTOMapper;

    @Override
    public void map(FaceConfigRootPointed<FaceWT004Entity> src, FaceWT004DTOv1 dst, MapperContext mapperContext) throws Exception {
        faceWidgetRestDTOMapper.map(src, dst, mapperContext);
        FaceWT004Entity wt004 = src.getConfigEntity();
        faceWT004Service.loadRestriction(src);

        dst
                .setKey(wt004.getKey())
                .setLabel(I18nCacheHolder.addId(wt004.getLabelI18nId()))
                .setImagesTwinClassFieldId(wt004.getImagesTwinClassFieldId())
                .setUploadable(wt004.getUploadable())
                .setRestrictionId(wt004.getTwinAttachmentRestriction() != null ? wt004.getTwinAttachmentRestriction().getId() : null);

        if (mapperContext.hasModeButNot(FaceWT004Modes.FaceWT0042TwinClassFieldMode.HIDE)) {
            faceWT004Service.loadImagesTwinClassFields(wt004);
            twinClassFieldRestDTOMapper.postpone(wt004.getImagesTwinClassField(), mapperContext.forkOnPoint(FaceWT004Modes.FaceWT0042TwinClassFieldMode.SHORT));
        }

        if (mapperContext.hasModeButNot(FaceWT004Modes.FaceWT0042AttachmentRestrictionMode.HIDE)) {
            // the restriction is already loaded above (the restriction id is always rendered)
            if (wt004.getTwinAttachmentRestriction() != null) {
                attachmentRestrictionRestDTOMapper.postpone(wt004.getTwinAttachmentRestriction(), mapperContext.forkOnPoint(FaceWT004Modes.FaceWT0042AttachmentRestrictionMode.SHOW));
            }
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<FaceConfigRootPointed<FaceWT004Entity>> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        faceWidgetRestDTOMapper.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(FaceWT004Modes.FaceWT0042TwinClassFieldMode.HIDE)) {
            faceWT004Service.loadImagesTwinClassFields(configs(srcCollection));
        }
        faceWT004Service.loadRestriction(srcCollection);
    }
}
