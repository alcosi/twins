package org.twins.core.mappers.rest.twinclass;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.controller.rest.annotation.MapperModeBinding;
import org.twins.core.controller.rest.annotation.MapperModePointerBinding;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dto.rest.twinclass.TwinClassDTOv1;
import org.twins.core.holder.I18nCacheHolder;
import org.twins.core.mappers.rest.RestSimpleDTOMapper;
import org.twins.core.mappers.rest.datalist.DataListRestDTOMapper;
import org.twins.core.mappers.rest.face.FaceRestDTOMapper;
import org.twins.core.mappers.rest.featurer.FeaturerParametrizedRestDTOMapper;
import org.twins.core.mappers.rest.link.LinkBackwardRestDTOMapper;
import org.twins.core.mappers.rest.link.LinkForwardRestDTOMapper;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.mappercontext.modes.*;
import org.twins.core.mappers.rest.permission.PermissionRestDTOMapper;
import org.twins.core.mappers.rest.resource.ResourceRestDTOMapper;
import org.twins.core.mappers.rest.twinstatus.TwinStatusRestDTOMapper;
import org.twins.core.service.datalist.DataListService;
import org.twins.core.service.i18n.I18nService;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.resource.ResourceService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinstatus.TwinStatusService;

import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.util.function.Predicate.not;


@Component
@RequiredArgsConstructor
@Slf4j
@MapperModeBinding(modes = {TwinClassTwinCounterMode.class})
public class TwinClassRestDTOMapper extends RestSimpleDTOMapper<TwinClassEntity, TwinClassDTOv1> {

    @Lazy
    @MapperModePointerBinding(modes = {
            TwinClassMode.class,
            TwinClassMode.TwinClassHead2TwinClassMode.class,
            TwinClassMode.TwinClassExtends2TwinClassMode.class,
            TwinClassSegmentMode.class,
            TwinClassFieldCollectionMode.class,
            TwinClassFieldCollectionFilterRequiredMode.class,
            TwinClassFieldCollectionFilterSystemMode.class,
            TwinClassTwinCounterMode.class
    })
    private final TwinClassRestDTOMapper twinClassRestDTOMapper;

    @MapperModePointerBinding(modes = TwinClassFieldMode.TwinClass2TwinClassFieldMode.class)
    private final TwinClassFieldRestDTOMapper twinClassFieldRestDTOMapper;

    @MapperModePointerBinding(modes = LinkMode.TwinClass2LinkMode.class)
    private final LinkForwardRestDTOMapper linkForwardRestDTOMapper;

    @MapperModePointerBinding(modes = LinkMode.TwinClass2LinkMode.class)
    private final LinkBackwardRestDTOMapper linkBackwardRestDTOMapper;

    @MapperModePointerBinding(modes = {
            DataListMode.TwinClassMarker2DataListMode.class,
            DataListMode.TwinClassTag2DataListMode.class,
            DataListMode.TwinClassFlavor2DataListMode.class
    })
    private final DataListRestDTOMapper dataListRestDTOMapper;

    @MapperModePointerBinding(modes = StatusMode.TwinClass2StatusMode.class)
    private final TwinStatusRestDTOMapper twinStatusRestDTOMapper;

    @MapperModePointerBinding(modes = PermissionMode.TwinClass2PermissionMode.class)
    private final PermissionRestDTOMapper permissionRestDTOMapper;

    @MapperModePointerBinding(modes = FeaturerMode.TwinClass2FeaturerMode.class)
    private final FeaturerParametrizedRestDTOMapper featurerParametrizedRestDTOMapper;

    @MapperModePointerBinding(modes = FaceMode.TwinClassPage2FaceMode.class)
    private final FaceRestDTOMapper faceRestDTOMapper;

    @MapperModePointerBinding(modes = TwinClassFreezeMode.TwinClass2TwinClassFreezeMode.class)
    private final TwinClassFreezeDTOMapper twinClassFreezeDTOMapper;

    @MapperModePointerBinding(modes = ResourceMode.TwinClass2ResourceMode.class)
    private final ResourceRestDTOMapper resourceRestDTOMapper;

    private final I18nService i18nService;
    private final ResourceService resourceService;
    private final TwinClassFieldService twinClassFieldService;
    private final TwinClassService twinClassService;
    private final TwinStatusService twinStatusService;
    private final LinkService linkService;
    private final DataListService dataListService;

    @Override
    public void map(TwinClassEntity src, TwinClassDTOv1 dst, MapperContext mapperContext) throws Exception {
        if (mapperContext.hasMode(TwinClassMode.DETAILED) || mapperContext.hasMode(TwinClassMode.MANAGED)) {
            resourceService.loadIconResources(src);
        }

        switch (mapperContext.getModeOrUse(TwinClassMode.DETAILED)) {
            case MANAGED:
                dst
                        .setId(src.getId())
                        .setKey(src.getKey())
                        .setHeadClassId(src.getHeadTwinClassId())
                        .setHeadClassIdSet(src.getHeadHierarchyClassIdSet())
                        .setAbstractClass(src.getAbstractt())
                        .setUniqueName(src.getUniqueName())
                        .setMarkersDataListId(src.getMarkerDataListId())
                        .setTagsDataListId(src.getTagDataListId())
                        .setFlavorsDataListId(src.getFlavorDataListId())
                        .setTwinClassFreezeId(src.getTwinClassFreezeId())
                        .setName(I18nCacheHolder.addId(src.getNameI18NId()))
                        .setDescription(I18nCacheHolder.addId(src.getDescriptionI18NId()))
                        .setIconDark(resourceService.getResourceUri(src.getIconDarkResource()))
                        .setIconLight(resourceService.getResourceUri(src.getIconLightResource()))
                        .setIconLightResourceId(src.getIconLightResourceId())
                        .setIconDarkResourceId(src.getIconDarkResourceId())
                        .setCreatedAt(src.getCreatedAt().toLocalDateTime())
                        .setHeadHunterFeaturerId(src.getHeadHunterFeaturerId())
                        .setHeadHunterParams(src.getHeadHunterParams())
                        .setAliasGeneratorFeaturerId(src.getAliasGeneratorFeaturerId())
                        .setAliasGeneratorParams(src.getAliasGeneratorParams())
                        .setViewPermissionId(src.getViewPermissionId())
                        .setCreatePermissionId(src.getCreatePermissionId())
                        .setNameI18nId(src.getNameI18NId())
                        .setDescriptionI18nId(src.getDescriptionI18NId())
                        .setExtendsClassId(src.getExtendsTwinClassId())
                        .setExtendsClassIdSet(src.getExtendedClassIdSet())
                        .setTwinflowSchemaSpace(src.getTwinflowSchemaSpace())
                        .setTwinClassSchemaSpace(src.getTwinClassSchemaSpace())
                        .setPermissionSchemaSpace(src.getPermissionSchemaSpace())
                        .setAliasSpace(src.getAliasSpace())
                        .setOwnerType(src.getOwnerType())
                        .setPageFaceId(src.getPageFaceId())
                        .setNavbarFaceId(src.getNavbarFaceId())
                        .setInheritedPageFaceId(src.getInheritedPageFaceId())
                        .setInheritedNavbarFaceId(src.getInheritedNavbarFaceId())
                        .setAssigneeRequired(src.getAssigneeRequired())
                        .setExternalId(src.getExternalId())
                        .setExternalProperties(src.getExternalProperties())
                        .setSegment(src.getSegment())
                        .setHasSegment(src.getHasSegment())
                        .setHeadHierarchyCounterDirectChildren(src.getHeadHierarchyCounterDirectChildren())
                        .setExtendsHierarchyCounterDirectChildren(src.getExtendsHierarchyCounterDirectChildren());
                if (mapperContext.hasModeButNot(ResourceMode.TwinClass2ResourceMode.HIDE)) {
                    // icon resources are already loaded above (icon urls are mapped in DETAILED/MANAGED)
                    resourceRestDTOMapper.postpone(src.getIconLightResource(), mapperContext.forkOnPoint(ResourceMode.TwinClass2ResourceMode.SHORT));
                    resourceRestDTOMapper.postpone(src.getIconDarkResource(), mapperContext.forkOnPoint(ResourceMode.TwinClass2ResourceMode.SHORT));
                }
                break;
            case DETAILED:
                dst
                        .setId(src.getId())
                        .setKey(src.getKey())
                        .setHeadClassId(src.getHeadTwinClassId())
//                        .setHeadClass(convertOrPostpone(src))
                        .setAbstractClass(src.getAbstractt())
                        .setUniqueName(src.getUniqueName())
                        .setMarkersDataListId(src.getMarkerDataListId())
                        .setTagsDataListId(src.getTagDataListId())
                        .setFlavorsDataListId(src.getFlavorDataListId())
                        .setTwinClassFreezeId(src.getTwinClassFreezeId())
                        .setName(I18nCacheHolder.addId(src.getNameI18NId()))
                        .setDescription(I18nCacheHolder.addId(src.getDescriptionI18NId()))
                        .setIconDark(resourceService.getResourceUri(src.getIconDarkResource()))
                        .setIconLight(resourceService.getResourceUri(src.getIconLightResource()))
                        .setCreatedAt(src.getCreatedAt().toLocalDateTime())
                        .setExternalId(src.getExternalId())
                        .setExternalProperties(src.getExternalProperties())
                        .setSegment(src.getSegment())
                        .setHasSegment(src.getHasSegment());
                break;
            case SHORT:
                dst
                        .setId(src.getId())
                        .setKey(src.getKey());
                break;
        }
        if (mapperContext.hasModeButNot(TwinClassExternalJsonMode.HIDE)) {
            dst.setExternalJson(src.getExternalJson());
        }
        if (mapperContext.hasModeButNot(TwinClassFieldCollectionMode.HIDE)) {
            twinClassFieldService.loadTwinClassFields(src);
            Stream<TwinClassFieldEntity> fieldsStream = src.getTwinClassFieldKit().getCollection().stream()
                    .filter(not(TwinClassFieldEntity::isBaseField));
            fieldsStream = switch (mapperContext.getModeOrUse(TwinClassFieldCollectionFilterRequiredMode.ANY)) {
                case ONLY -> fieldsStream.filter(TwinClassFieldEntity::getRequired);
                case ONLY_NOT -> fieldsStream.filter(not(TwinClassFieldEntity::getRequired));
                default -> fieldsStream;
            };
            fieldsStream = switch (mapperContext.getModeOrUse(TwinClassFieldCollectionFilterSystemMode.ANY)) {
                case ONLY -> fieldsStream.filter(TwinClassFieldEntity::getSystem);
                case ONLY_NOT -> fieldsStream.filter(not(TwinClassFieldEntity::getSystem));
                default -> fieldsStream;
            };
            List<TwinClassFieldEntity> collect = fieldsStream.toList();

            dst.setFieldIds(collect.stream().map(TwinClassFieldEntity::getId).collect(Collectors.toSet()));
            twinClassFieldRestDTOMapper.postpone(collect, mapperContext.forkOnPoint(TwinClassFieldMode.TwinClass2TwinClassFieldMode.HIDE)); //todo only required
        }
        if (mapperContext.hasModeButNot(LinkMode.TwinClass2LinkMode.HIDE)) {
            //todo think over beforeCollectionConversion optimization
            LinkService.FindTwinClassLinksResult findTwinClassLinksResult = linkService.findLinks(src.getId());
            dst
                    .setForwardLinkMap(linkForwardRestDTOMapper.convertMap(findTwinClassLinksResult.getForwardLinks(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(LinkMode.TwinClass2LinkMode.SHORT))))
                    .setBackwardLinkMap(linkBackwardRestDTOMapper.convertMap(findTwinClassLinksResult.getBackwardLinks(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(LinkMode.TwinClass2LinkMode.SHORT))));
        }
        if (mapperContext.hasModeButNot(StatusMode.TwinClass2StatusMode.HIDE)) {
            twinStatusService.loadStatuses(src);
            dst.setStatusIds(src.getTwinStatusKit().getIdSet());
            twinStatusRestDTOMapper.postpone(src.getTwinStatusKit(), mapperContext.forkOnPoint(StatusMode.TwinClass2StatusMode.SHORT));
        }
        if (mapperContext.hasModeButNot(DataListMode.TwinClassMarker2DataListMode.HIDE) && src.getMarkerDataListId() != null) {
            twinClassService.loadMarkerDataList(src);
            dst.setMarkersDataListId(src.getMarkerDataListId());
            dataListRestDTOMapper.postpone(src.getMarkerDataList(), mapperContext.forkOnPoint(DataListMode.TwinClassMarker2DataListMode.SHORT));
        }
        if (mapperContext.hasModeButNot(DataListMode.TwinClassFlavor2DataListMode.HIDE) && src.getFlavorDataListId() != null) {
            twinClassService.loadFlavorDataList(src);
            dst.setFlavorsDataListId(src.getFlavorDataListId());
            dataListRestDTOMapper.postpone(src.getFlavorDataList(), mapperContext.forkOnPoint(DataListMode.TwinClassFlavor2DataListMode.SHORT));
        }
        if (mapperContext.hasModeButNot(DataListMode.TwinClassTag2DataListMode.HIDE) && src.getTagDataListId() != null) {
            twinClassService.loadTagDataList(src);
            dst.setTagsDataListId(src.getTagDataListId());
            dataListRestDTOMapper.postpone(src.getTagDataList(), mapperContext.forkOnPoint(DataListMode.TwinClassTag2DataListMode.SHORT));
        }
        if (mapperContext.hasModeButNot(TwinClassMode.TwinClassHead2TwinClassMode.HIDE) && src.getHeadTwinClassId() != null) {
            twinClassService.loadHeadTwinClass(src);
            dst.setHeadClassId(src.getHeadTwinClassId());
            twinClassRestDTOMapper.postpone(src.getHeadTwinClass(), mapperContext.forkOnPoint(TwinClassMode.TwinClassHead2TwinClassMode.SHORT));
        }
        if (mapperContext.hasModeButNot(TwinClassMode.TwinClassExtends2TwinClassMode.HIDE) && src.getExtendsTwinClassId() != null) {
            twinClassService.loadExtendsTwinClass(src);
            dst.setExtendsClassId(src.getExtendsTwinClassId());
            //todo perhaps we need to postpone all extended classes
            twinClassRestDTOMapper.convertOrPostpone(src.getExtendsTwinClass(), mapperContext.forkOnPoint(TwinClassMode.TwinClassExtends2TwinClassMode.SHORT));
        }
        if (mapperContext.hasModeButNot(PermissionMode.TwinClass2PermissionMode.HIDE) &&
                (src.getViewPermissionId() != null || src.getCreatePermissionId() != null)) {
            twinClassService.loadPermissions(src);
            dst
                    .setViewPermissionId(src.getViewPermissionId())
                    .setCreatePermissionId(src.getCreatePermissionId());
            permissionRestDTOMapper.postpone(src.getViewPermission(), mapperContext.forkOnPoint(PermissionMode.TwinClass2PermissionMode.SHORT));
            permissionRestDTOMapper.postpone(src.getCreatePermission(), mapperContext.forkOnPoint(PermissionMode.TwinClass2PermissionMode.SHORT));
        }
        if (mapperContext.hasModeButNot(FeaturerMode.TwinClass2FeaturerMode.HIDE)) {
            dst.setHeadHunterFeaturerId(src.getHeadHunterFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getHeadHunterFeaturerId(), src.getHeadHunterParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClass2FeaturerMode.SHORT)));
            dst.setAliasGeneratorFeaturerId(src.getAliasGeneratorFeaturerId());
            featurerParametrizedRestDTOMapper.postpone(src.getAliasGeneratorFeaturerId(), src.getAliasGeneratorParams(), mapperContext.forkOnPoint(mapperContext.getModeOrUse(FeaturerMode.TwinClass2FeaturerMode.SHORT)));
        }
        if (mapperContext.hasModeButNot(FaceMode.TwinClassPage2FaceMode.HIDE)) {
            twinClassService.loadFaces(src);
            faceRestDTOMapper.postpone(src.getPageFace(), mapperContext.forkOnPoint(FaceMode.TwinClassPage2FaceMode.SHORT));
            dst.setPageFaceId(src.getPageFaceId());
        }
        if (mapperContext.hasModeButNot(TwinClassSegmentMode.HIDE)) {
            twinClassService.loadSegments(src);
            dst.setSegmentClassIds(src.getSegmentTwinsClassKit().getIdSet());
            postpone(src.getSegmentTwinsClassKit(), mapperContext.forkAndExclude(TwinClassSegmentMode.SHOW));
        }
        if (mapperContext.hasModeButNot(TwinClassFreezeMode.TwinClass2TwinClassFreezeMode.HIDE)) {
            twinClassService.loadFreeze(src);
            twinClassFreezeDTOMapper.postpone(src.getTwinClassFreeze(), mapperContext.forkOnPoint(TwinClassFreezeMode.TwinClass2TwinClassFreezeMode.SHORT));
        }
        if (mapperContext.hasModeButNot(TwinClassTwinCounterMode.HIDE)) {
            twinClassService.loadTwinCounter(src);
            dst.setTwinCounter(src.getTwinCounter());
        }
    }

    @Override
    public void beforeCollectionConversion(Collection<TwinClassEntity> srcCollection, MapperContext mapperContext) throws Exception {
        super.beforeCollectionConversion(srcCollection, mapperContext);
        if (mapperContext.hasModeButNot(StatusMode.TwinClass2StatusMode.HIDE)) {
            twinStatusService.loadStatuses(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassFieldCollectionMode.HIDE)) {
            twinClassFieldService.loadTwinClassFields(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassMode.TwinClassHead2TwinClassMode.HIDE)) {
            twinClassService.loadHeadTwinClasses(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassMode.TwinClassExtends2TwinClassMode.HIDE)) {
            twinClassService.loadExtendsTwinClasses(srcCollection);
        }
        if (mapperContext.hasModeButNot(DataListOptionMode.TwinClassMarker2DataListOptionMode.HIDE)) {
            twinClassService.loadMarkerDataList(srcCollection, true);
        }
        if (mapperContext.hasModeButNot(DataListMode.TwinClassFlavor2DataListMode.HIDE)) {
            twinClassService.loadFlavorDataList(srcCollection, true);
        }
        if (mapperContext.hasModeButNot(DataListOptionMode.TwinClassTag2DataListOptionMode.HIDE)) {
            twinClassService.loadTagDataList(srcCollection);
        }
        if (mapperContext.hasModeButNot(PermissionMode.TwinClass2PermissionMode.HIDE)) {
            twinClassService.loadPermissions(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassSegmentMode.HIDE)) {
            twinClassService.loadSegments(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassFreezeMode.TwinClass2TwinClassFreezeMode.HIDE)) {
            twinClassService.loadFreeze(srcCollection);
        }
        if (mapperContext.hasMode(TwinClassMode.DETAILED) || mapperContext.hasMode(TwinClassMode.MANAGED)) {
            resourceService.loadIconResources(srcCollection);
        }
        if (mapperContext.hasModeButNot(TwinClassTwinCounterMode.HIDE)) {
            twinClassService.loadTwinCounter(srcCollection);
        }
    }

    @Override
    public boolean hideMode(MapperContext mapperContext) {
        return mapperContext.hasModeOrEmpty(TwinClassMode.HIDE);
    }

    @Override
    public String getObjectCacheId(TwinClassEntity src) {
        return src.getId().toString();
    }
}
