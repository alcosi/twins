package org.twins.core.mappers.rest.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinStatusEntity;
import org.twins.core.dto.rest.twin.TwinBaseDTOv1;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListOptionRestDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.*;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinclass.TwinClassRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.mappers.rest.user.UserRestDTOMapper;
import org.twins.core.service.face.FaceService;
import org.twins.core.service.twin.TwinAliasService;
import org.twins.core.service.twin.TwinService;

import java.util.Collection;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
@MapperModeBinding(modes = {TwinMode.class, RelationTwinMode.TwinByHeadMode.class,
        TwinAliasCollectionMode.class, TwinAliasCollectionFilterArchivedMode.class})
public class TwinBaseRestDTOMapper extends RestSimpleDTOMapper<TwinEntity, TwinBaseDTOv1> {
    @MapperModePointerBinding(modes = {UserMode.Twin2UserMode.class})
    final UserRestDTOMapper userDTOMapper;

    @MapperModePointerBinding(modes = {StatusMode.Twin2StatusMode.class})
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper;

    @MapperModePointerBinding(modes = {TwinAliasCollectionMode.class, TwinAliasCollectionFilterArchivedMode.class})
    private final TwinAliasRestDTOMapper twinAliasRestDTOMapper;

    @MapperModePointerBinding(modes = {FaceMode.Twin2FaceMode.class})
    private final FaceRestDTOMapper faceRestDTOMapper;

    @MapperModePointerBinding(modes = {DataListOptionMode.TwinFlavor2DataListOptionMode.class})
    private final DataListOptionRestDTOMapper dataListOptionRestDTOMapper;

    @MapperModePointerBinding(modes = {ResourceMode.Twin2ResourceMode.class})
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    @Lazy
    @Autowired
    @MapperModePointerBinding(modes = {TwinClassMode.Twin2TwinClassMode.class})
    private TwinClassRestDTOMapper twinClassRestDTOMapper;

    private final FaceService faceService;
    private final TwinService twinService;
    private final TwinAliasService twinAliasService;

    @Override
    public void map(TwinEntity src, TwinBaseDTOv1 dst, MapperContext mapperContext) throws Exception {
        switch (mapperContext.getModeOrUse(TwinMode.SHORT)) {
            case DETAILED ->
                dst
                        .id(src.getId())
                        .name(src.getName())
                        .externalId(src.getExternalId())
                        .headTwinId(src.getHeadTwinId())
                        .headTwinIdSet(src.getHeadTwinsIdSet())
                        .assignerUserId(src.getAssignerUserId())
                        .authorUserId(src.getCreatedByUserId())
                        .statusId(twinService.getStatusOrFreeze(src).getId())
                        .twinClassId(src.getTwinClassId())
                        .flavorDataListOptionId(src.getFlavorDataListOptionId())
                        .iconResourceId(twinService.resolveIconResourceId(src))
                        .description(src.getDescription())
                        .ownerBusinessAccountId(src.getOwnerBusinessAccountId())
                        .ownerUserId(src.getOwnerUserId())
                        .createdAt(src.getCreatedAt() != null ? src.getCreatedAt().toLocalDateTime() : null)
                        .worklogTotal(src.getWorklogTotal())
                        .pageFaceId(faceService.resolvePageFaceId(src))
                        .navbarFaceId(faceService.resolveNavbarFaceId(src))
                        .freeze(twinService.checkIsFreezeStatus(src));
            case SHORT ->
                dst
                        .id(src.getId())
                        .name(src.getName())
                        .freeze(twinService.checkIsFreezeStatus(src));
        }
        dst
                .sortOrder(src.getSortOrder())
                .mainAlias(src.getMainAlias());
        if (mapperContext.hasModeButNot(StatusMode.Twin2StatusMode.HIDE)) {
            TwinStatusEntity statusEntity = twinService.getStatusOrFreeze(src);
            dst.statusId(statusEntity.getId());
            twinStatusRestDTOMapper.postpone(statusEntity, mapperContext.forkOnPoint(StatusMode.Twin2StatusMode.SHORT));

        }
        if (mapperContext.hasModeButNot(UserMode.Twin2UserMode.HIDE)) {
            dst
                    .assignerUserId(src.getAssignerUserId())
                    .authorUserId(src.getCreatedByUserId())
                    .ownerUserId(src.getOwnerUserId());
            twinService.loadUser(src);
            userDTOMapper.convertOrPostpone(src.getAssignerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(src.getCreatedByUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));
            userDTOMapper.convertOrPostpone(src.getOwnerUser(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(UserMode.Twin2UserMode.SHORT)));

        }
        if (mapperContext.hasModeButNot(TwinClassMode.Twin2TwinClassMode.HIDE)) {
            dst.twinClassId(src.getTwinClassId());
            twinClassRestDTOMapper.convertOrPostpone(src.getTwinClass(), mapperContext.forkOnPoint(TwinClassMode.Twin2TwinClassMode.SHORT)); //todo deep recursion risk
        }

        if (mapperContext.hasModeButNot(RelationTwinMode.TwinByHeadMode.WHITE)) {
            twinService.loadHead(src);
            dst.headTwinId(src.getHeadTwinId());
            this.convertOrPostpone(src.getHeadTwin(), mapperContext.forkOnPoint(RelationTwinMode.TwinByHeadMode.GREEN));  //head twin will be much less detail
        }
        if (mapperContext.hasModeButNot(TwinAliasCollectionMode.HIDE)) {
            twinAliasService.loadAliases(src);
            Stream<TwinAliasEntity> aliasesStream = src.getTwinAliases().getList().stream();
            aliasesStream = switch (mapperContext.getModeOrUse(TwinAliasCollectionFilterArchivedMode.ONLY_NOT)) {
                case ONLY -> aliasesStream.filter(TwinAliasEntity::isArchived);
                case ONLY_NOT -> aliasesStream.filter(alias -> !alias.isArchived());
                default -> aliasesStream;
            };
            dst.aliases(twinAliasRestDTOMapper.convertCollection(aliasesStream.toList(), mapperContext));
        }
        if (mapperContext.hasModeButNot(FaceMode.Twin2FaceMode.HIDE)) {
            twinService.loadFaces(src);
            dst
                    .navbarFaceId(faceService.resolveNavbarFaceId(src))
                    .pageFaceId(faceService.resolvePageFaceId(src));
            faceRestDTOMapper.postpone(src.getPageFace(), mapperContext.forkOnPoint(FaceMode.Twin2FaceMode.SHORT));
            faceRestDTOMapper.postpone(src.getNavbarFace(), mapperContext.forkOnPoint(FaceMode.Twin2FaceMode.SHORT));
        }
        if (mapperContext.hasModeButNot(DataListOptionMode.TwinFlavor2DataListOptionMode.HIDE)) {
            dst.flavorDataListOptionId(src.getFlavorDataListOptionId());
            twinService.loadFlavorDataListOption(src);
            dataListOptionRestDTOMapper.postpone(src.getFlavorDataListOption(), mapperContext.forkOnPoint(DataListOptionMode.TwinFlavor2DataListOptionMode.SHORT));
        }
        if (mapperContext.hasModeButNot(ResourceMode.Twin2ResourceMode.HIDE)) {
            // resolved icon: the twin's own resource, or the twin class fallback (light first, then dark)
            dst.iconResourceId(twinService.resolveIconResourceId(src));
            twinService.loadIconResource(src);
            resourceRestDTOMapper.postpone(src.getIconResource(), mapperContext.forkOnPoint(ResourceMode.Twin2ResourceMode.SHORT));
        }
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(TwinMode.HIDE);
    }

    @Override
    public String getObjectCacheId(TwinEntity src) {
        return src.getId().toString();
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(TwinAliasCollectionMode.HIDE))
            twinAliasService.loadAliases(srcCollection);
        if (mapperContext.hasModeButNot(RelationTwinMode.TwinByHeadMode.WHITE)) {
            twinService.loadHead(srcCollection);
        }
        if (mapperContext.hasModeButNot(UserMode.Twin2UserMode.HIDE)) {
            twinService.loadUser(srcCollection);
        }
        if (mapperContext.hasModeButNot(FaceMode.Twin2FaceMode.HIDE)) {
            twinService.loadFaces(srcCollection);
        }
        if (mapperContext.hasModeButNot(DataListOptionMode.TwinFlavor2DataListOptionMode.HIDE)) {
            twinService.loadFlavorDataListOption(srcCollection);
        }
        if (mapperContext.hasModeButNot(ResourceMode.Twin2ResourceMode.HIDE)) {
            twinService.loadIconResource(srcCollection);
        }
    }

}
