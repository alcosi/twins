package org.twins.core.featurer.fieldtyper;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections.CollectionUtils;
import org.cambium.common.EasyLoggable;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.MapUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.annotations.Featurer;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.params.FeaturerParamBoolean;
import org.cambium.featurer.params.FeaturerParamInt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.specifications.twin.TwinSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinLinkEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.domain.TwinField;
import org.twins.core.domain.search.TwinFieldValueSearchId;
import org.twins.core.domain.twinlink.TwinLinkCreate;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.FeaturerTwins;
import org.twins.core.featurer.fieldtyper.descriptor.FieldDescriptorLink;
import org.twins.core.featurer.fieldtyper.storage.TwinFieldStorageLink;
import org.twins.core.featurer.fieldtyper.value.FieldValueLink;
import org.twins.core.featurer.params.FeaturerParamUUIDTwinsLinkId;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.twinlink.TwinLinkService;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Lazy
@Component
@Featurer(id = FeaturerTwins.ID_1310,
        name = "Linked twin",
        description = "")
public class FieldTyperLink extends FieldTyper<FieldDescriptorLink, FieldValueLink, TwinFieldStorageLink, TwinFieldValueSearchId> {
    public static final Integer ID = 1310;

    @Lazy
    @Autowired
    LinkService linkService;
    @Lazy
    @Autowired
    TwinLinkService twinLinkService;

    @FeaturerParam(name = "Link", description = "", order = 1)
    public static final FeaturerParamUUIDTwinsLinkId linkUUID = new FeaturerParamUUIDTwinsLinkId("linkUUID");

    @FeaturerParam(name = "Long list threshold", description = "If options count is bigger then given threshold longList type will be used", order = 2)
    public static final FeaturerParamInt longListThreshold = new FeaturerParamInt("longListThreshold");

    @FeaturerParam(name = "Is forward", description = "If true, the link is forward for the field's class: the twin is the link src and the far twin is the dst. "
            + "If false, the link is backward: the field displays the link src twin. "
            + "The direction must be configured explicitly — it can not be detected from the link class pair anymore, links between the same class on both ends are allowed.",
            order = 3, optional = true, defaultValue = "true")
    public static final FeaturerParamBoolean isForward = new FeaturerParamBoolean("isForward");

    @Override
    protected FieldDescriptorLink getFieldDescriptor(TwinClassFieldEntity twinClassFieldEntity, Properties properties) throws ServiceException {
        LinkEntity linkEntity = linkService.findEntitySafe(linkUUID.extract(properties));
        FieldDescriptorLink fieldDescriptorLink = new FieldDescriptorLink()
                .multiple(allowMultiply(linkEntity, twinClassFieldEntity))
                .linkId(linkEntity.getId());
// todo now only long list supported, because of pagination problems

//        long listSize = twinLinkService.countValidDstTwins(linkEntity, twinClassFieldEntity.getTwinClass());
//        if (listSize > longListThreshold.extract(properties))
//            fieldDescriptorLink.linkId(linkEntity.getId());
//        else {
//            fieldDescriptorLink.dstTwins(twinLinkService.findValidDstTwins(linkEntity, twinClassFieldEntity.getTwinClass()));
//            if(listSize != fieldDescriptorLink.dstTwins().size())
//                throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_HIERARCHY_ERROR, twinClassFieldEntity.getTwinClass().getId() + " / " + listSize + " / " + fieldDescriptorLink.dstTwins().size());
//        }
        return fieldDescriptorLink;
    }

    protected boolean allowMultiply(LinkEntity linkEntity, TwinClassFieldEntity twinClassFieldEntity) throws ServiceException {
        twinClassFieldService.loadTwinClass(twinClassFieldEntity);
        return linkEntity.getType().isMany() && linkService.isBackwardLink(linkEntity, twinClassFieldEntity.getTwinClass());
    }

    //todo check if this method works correctly for fields that display backward links
    @Override
    protected void serializeValue(Properties properties, TwinEntity twin, FieldValueLink value, TwinChangesCollector twinChangesCollector) throws ServiceException {
        LinkEntity linkEntity = linkService.findEntitySafe(linkUUID.extract(properties));
        List<TwinEntity> farTwins = value.getItems() != null ? value.getItems() : new ArrayList<>();
        List<TwinLinkEntity> newTwinLinks = new ArrayList<>(farTwins.size());
        for (TwinEntity farTwin : farTwins) // the field value carries only the far twins, the twin_link to each is built here
            newTwinLinks.add(new TwinLinkEntity()
                    .setLinkId(linkEntity.getId())
                    .setLink(linkEntity)
                    .setDstTwinId(farTwin.getId())
                    .setDstTwin(farTwin));
        if (newTwinLinks.size() > 1 && !allowMultiply(linkEntity, value.getTwinClassField()))
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_MULTIPLY_OPTIONS_ARE_NOT_ALLOWED, value.getTwinClassField().easyLog(EasyLoggable.Level.NORMAL) + " multiply links are not allowed");
        if (linkEntity.getRelationTwinClassId() != null && !newTwinLinks.isEmpty())
            // link-field writes create/update twin_links directly, bypassing the relation twin lifecycle
            // (no relationTwinFields carrier here, no relink relationTwinId wiring) — fail fast instead of a silent half-entity.
            // Pure deletion (empty list) stays allowed: the twin_link AFTER DELETE trigger removes the relation twin.
            throw new ServiceException(ErrorCodeTwins.TWIN_LINK_INCORRECT,
                    linkEntity.logShort() + " with relation_twin_class_id is not supported via link-typed fields: use the twin links[] API");
        twinLinkService.prepareTwinLinks(twin, TwinLinkCreate.wrapAll(newTwinLinks));
        LinkService.LinkDirection linkDirection = linkService.detectLinkDirection(linkEntity, twin.getTwinClass());
        Collection<TwinLinkEntity> storedLinksList;
        twinLinkService.loadTwinLinks(twin); //todo optimize loading for backward links
        Map<UUID, TwinLinkEntity> storedLinksMap = null; // key is links dstTwinId
        switch (linkDirection) {
            case forward:
                storedLinksList = twin.getTwinLinks().getForwardLinks().getGrouped(linkEntity.getId());
                if (CollectionUtils.isNotEmpty(storedLinksList))
                    storedLinksMap = storedLinksList.stream().collect(Collectors.toMap(TwinLinkEntity::getDstTwinId, Function.identity()));
                break;
            case backward:
                storedLinksList = twin.getTwinLinks().getBackwardLinks().getGrouped(linkEntity.getId());
                if (CollectionUtils.isNotEmpty(storedLinksList))
                    storedLinksMap = storedLinksList.stream().collect(Collectors.toMap(TwinLinkEntity::getSrcTwinId, Function.identity()));
                break;
            default:
                throw new ServiceException(ErrorCodeTwins.TWIN_LINK_INCORRECT, linkEntity.logShort() + " can not detect link direction for " + twin.getTwinClass().logShort());
        }
        if (FieldValueChangeHelper.isSingleValueAdd(newTwinLinks, storedLinksMap)) {
            TwinLinkEntity twinLinkEntity = newTwinLinks.getFirst();
            twinChangesCollector.add(twinLinkEntity);
            twinChangesCollector.getHistoryCollector().add(historyService.linkCreated(twinLinkEntity));
            return;
        }
        if (FieldValueChangeHelper.isAnyToSingleValueUpdate(newTwinLinks, storedLinksMap)) {
            TwinLinkEntity newLink = newTwinLinks.getFirst(); //wh have only one element
            TwinLinkEntity storedLink = MapUtils.pullAny(storedLinksMap); // we will update any of existed link it doesn't matter which one. all other will be deleted
            if (!TwinLinkService.equalsInSrcTwinIdAndDstTwinId(newLink, storedLink)) {
                newLink.setId(storedLink.getId());
                if (linkDirection == LinkService.LinkDirection.forward) {
                    log.info("{} is already exists and dstTwin will be updated to {}", storedLink.logShort(), newLink.getDstTwinId());
                    twinChangesCollector.getHistoryCollector().add(historyService.linkUpdated(newLink, storedLink.getDstTwin(), true));
                } else {
                    log.info("{} is already exists and srcTwin will be updated to {}", storedLink.logShort(), newLink.getSrcTwinId());
                    twinChangesCollector.getHistoryCollector().add(historyService.linkUpdated(newLink, storedLink.getSrcTwin(), false));
                }
                twinChangesCollector.add(newLink);
            }
            deleteOutOfDateLinks(twinChangesCollector, storedLinksMap);
            return;
        }
        UUID linkTargetTwinId; // it will be different for link direction
        //removing not changes links
        if (MapUtils.isNotEmpty(storedLinksMap)) {
            Iterator<TwinLinkEntity> iterator = newTwinLinks.listIterator();
            while (iterator.hasNext()) {
                TwinLinkEntity twinLinkEntity = iterator.next();
                if (linkDirection == LinkService.LinkDirection.forward)
                    linkTargetTwinId = twinLinkEntity.getDstTwinId();
                else
                    linkTargetTwinId = twinLinkEntity.getSrcTwinId();
                if (storedLinksMap.containsKey(linkTargetTwinId)) {
                    storedLinksMap.remove(linkTargetTwinId); // if link is already saved we remove is from list, because all remained list elements will be deleted from database (pretty logic inversion)
                    iterator.remove(); // also we need to remove it newLinks list, there is no need to save it
                }
            }
        }
        // here we have storedLinksMap either empty, either with out-of-dated elements
        for (TwinLinkEntity twinLinkEntity : newTwinLinks) {
            if (storedLinksMap == null) {  // no links remains in storageLinks
                twinChangesCollector.add(twinLinkEntity);
                twinChangesCollector.getHistoryCollector().add(historyService.linkCreated(twinLinkEntity));
            } else {
                TwinLinkEntity dbTwinLink = MapUtils.pullAny(storedLinksMap);
                if (dbTwinLink != null) {
                    log.warn(dbTwinLink.logShort() + " will be updated");
                    twinLinkEntity.setId(dbTwinLink.getId());
                    twinChangesCollector.add(twinLinkEntity);
                    twinChangesCollector.getHistoryCollector().add(historyService.linkUpdated(twinLinkEntity, dbTwinLink.getDstTwin(), linkDirection == LinkService.LinkDirection.forward));
                } else {
                    twinChangesCollector.add(twinLinkEntity);
                    twinChangesCollector.getHistoryCollector().add(historyService.linkCreated(twinLinkEntity));
                }
            }
        }
        deleteOutOfDateLinks(twinChangesCollector, storedLinksMap);
    }

    public void deleteOutOfDateLinks(TwinChangesCollector twinChangesCollector, Map<UUID, TwinLinkEntity> outOfDateStoredLinksMap) {
        if (outOfDateStoredLinksMap != null && CollectionUtils.isNotEmpty(outOfDateStoredLinksMap.entrySet())) { // old values must be deleted
            for (TwinLinkEntity twinLinkEntity : outOfDateStoredLinksMap.values()) {
                twinChangesCollector.getHistoryCollector().add(historyService.linkDeleted(twinLinkEntity));
            }
            twinChangesCollector.deleteAll(outOfDateStoredLinksMap.values());
        }
    }

    @Override
    protected FieldValueLink deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
        TwinEntity twinEntity = twinField.getTwin();
        LinkEntity linkEntity = linkService.findEntitySafe(linkUUID.extract(properties));
        LinkService.LinkDirection linkDirection = linkService.detectLinkDirection(linkEntity, twinField.getTwin().getTwinClass());
        twinLinkService.loadTwinLinks(twinEntity);
        List<TwinLinkEntity> twinLinkEntityList;
        if (linkDirection == LinkService.LinkDirection.forward)
            twinLinkEntityList = twinEntity.getTwinLinks().getForwardLinks().getGrouped(linkEntity.getId());
        else
            twinLinkEntityList = twinEntity.getTwinLinks().getBackwardLinks().getGrouped(linkEntity.getId());
        FieldValueLink ret = new FieldValueLink(twinField.getTwinClassField());
        if (CollectionUtils.isNotEmpty(twinLinkEntityList)) {
            // the far twins ARE the field value — the twin_link to each is rebuilt on serialize
            if (linkDirection == LinkService.LinkDirection.forward)
                twinLinkService.loadDstTwin(twinLinkEntityList);
            else
                twinLinkService.loadSrcTwin(twinLinkEntityList);
            List<TwinEntity> farTwins = new ArrayList<>(twinLinkEntityList.size());
            for (TwinLinkEntity twinLinkEntity : twinLinkEntityList)
                farTwins.add(linkDirection == LinkService.LinkDirection.forward ? twinLinkEntity.getDstTwin() : twinLinkEntity.getSrcTwin());
            ret.setItems(farTwins);
        } else {
            ret.undefine();
        }
        ret.setForwardLink(linkDirection == LinkService.LinkDirection.forward);
        return ret;
    }

    public UUID getLinkId(HashMap<String, String> fieldTyperParams) throws ServiceException {
        Properties properties = featurerService.extractProperties(this, fieldTyperParams);
        return getLinkId(properties);
    }

    public UUID getLinkId(Properties properties) throws ServiceException {
        return linkUUID.extract(properties);
    }

    /**
     * Twin search by a link-typed field: the twin has a twin_link of the field's link (linkUUID param) to the
     * given twin id(s) as dstTwin. The link id comes from the field typer params, the searched dst twin ids come
     * as {@link TwinFieldValueSearchId#getIdList()} / {@link TwinFieldValueSearchId#getIdExcludeList()}.
     * The NULLIFY_MARKER uuid (ffffffff-ffff-ffff-ffff-ffffffffffff), when present in a list, means
     * "no twin_link of this link at all" (idList) / "at least one twin_link of this link" (idExcludeList);
     * the marker must be the only element of its list and can not be sent in both lists at the same time.
     * <p>
     * Supported for forward links only (isForward param, default true — the searched twin's class is the link
     * src, the matched far twin is the dst): for fields displaying a backward link (isForward=false) the field
     * value is the link src twin (see {@link #deserializeValue}), so a dst-oriented search would silently
     * contradict the displayed value — such fields are rejected with
     * {@link ErrorCodeTwins#FIELD_TYPER_SEARCH_NOT_IMPLEMENTED} until a direction-aware search exists.
     */
    @Override
    public Specification<TwinEntity> searchBy(TwinFieldValueSearchId search) throws ServiceException {
        TwinClassFieldEntity twinClassField = search.getTwinClassFieldEntity();
        if (twinClassField == null)
            throw new ServiceException(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED,
                    this.getClass().getSimpleName() + " searchBy: twinClassFieldEntity is not set in the search object");
        Properties properties = featurerService.extractProperties(this, twinClassField.getFieldTyperParams());
        UUID linkId = linkUUID.extract(properties);
        validateLinkIsForwardForField(twinClassField, properties);
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdList(), "idList");
        validateNullifyMarkerIsNotMixed(twinClassField, search.getIdExcludeList(), "idExcludeList");
        if (containsNullifyMarker(search.getIdList()) && containsNullifyMarker(search.getIdExcludeList()))
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be used in both idList and idExcludeList at the same time");
        return TwinSpecification.checkFieldLink(search, linkId);
    }

    /**
     * Fails fast for fields configured with a backward link (isForward=false) instead of silently returning
     * rows that contradict the displayed field value: the search matches twin_link.dst_twin_id (the searched
     * twin is the link src), while a backward link field displays the link src twin of the stored twin_link rows.
     */
    private void validateLinkIsForwardForField(TwinClassFieldEntity twinClassField, Properties properties) throws ServiceException {
        if (!isForward.extract(properties))
            throw new ServiceException(ErrorCodeTwins.FIELD_TYPER_SEARCH_NOT_IMPLEMENTED,
                    twinClassField.logNormal() + " twin search by a link-typed field is supported for forward links only (isForward=true), this field is configured with isForward=false");
    }

    private boolean containsNullifyMarker(Set<UUID> ids) {
        return ids != null && ids.contains(UuidUtils.NULLIFY_MARKER);
    }

    private void validateNullifyMarkerIsNotMixed(TwinClassFieldEntity twinClassField, Set<UUID> ids, String listName) throws ServiceException {
        if (ids != null && ids.contains(UuidUtils.NULLIFY_MARKER) && ids.size() > 1)
            throw new ServiceException(ErrorCodeTwins.TWIN_FIELD_VALUE_INCORRECT,
                    twinClassField.logNormal() + " NULLIFY_MARKER can not be combined with other twin ids in " + listName);
    }
}
