package org.twins.core.featurer.fieldtyper.storage;

import jakarta.persistence.criteria.*;
import lombok.RequiredArgsConstructor;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.FeaturerService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.twins.core.dao.link.LinkEntity;
import org.twins.core.dao.specifications.GroupExpressionProvider;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twin.TwinLinkEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.FieldTyperLink;
import org.twins.core.service.link.LinkService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.core.service.twinlink.TwinLinkService;

import java.util.*;

@Component
@RequiredArgsConstructor
public class TwinFieldStorageLink extends TwinFieldStorage {
    private final TwinLinkService twinLinkService;
    @Lazy
    private final FeaturerService featurerService;
    @Lazy
    private final LinkService linkService;
    @Lazy
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public void load(Kit<TwinEntity, UUID> twinsKit) throws ServiceException {
        twinLinkService.loadTwinLinks(twinsKit.getCollection());
    }

    @Override
    public boolean hasStrictValues(UUID twinClassFieldId) {
        return false;
    }

    @Override
    public boolean isLoaded(TwinEntity twinEntity) {
        return twinEntity.getTwinLinks() != null;
    }

    @Override
    public void initEmpty(TwinEntity twinEntity) {
        twinEntity.setTwinLinks(TwinLinkService.FindTwinLinksResult.EMPTY);
    }

    @Override
    public Collection<UUID> findUsedFields(UUID twinClassId, Set<UUID> twinClassFieldIdSet) {
        return Collections.EMPTY_LIST;
    }

    @Override
    public void replaceTwinClassFieldForTwinsOfClass(UUID twinClassId, UUID fromTwinClassFieldId, UUID toTwinClassFieldId) {
        //nothing to replace
    }

    public void deleteTwinFieldsForTwins(Map<UUID, Set<UUID>> deleteMap) {
//        twinLinkService.deleteTwinLinks();
    };

    @Override
    boolean canBeMerged(Object o) {
        return isSameClass(o);
    }

    /**
     * GROUP BY the far twin of the field's link, matching the field value semantics (value items carry
     * far twins): forward links group each twin by the dst twin of its twin_link rows, backward links —
     * by the src twin. Twins without a link row fall into the null group (LEFT join), same as other
     * field storages.
     */
    @Override
    public GroupExpressionProvider<TwinEntity> countGroup(TwinClassFieldEntity field) throws ServiceException {
        FieldTyperLink fieldTyper = featurerService.getFeaturer(field.getFieldTyperFeaturerId(), FieldTyperLink.class);
        LinkEntity link = linkService.findEntitySafe(fieldTyper.getLinkId(field.getFieldTyperParams()));
        twinClassFieldService.loadTwinClass(field);
        LinkService.LinkDirection direction = linkService.detectLinkDirection(link, field.getTwinClass());
        if (direction == LinkService.LinkDirection.invalid)
            throw new ServiceException(ErrorCodeTwins.TWIN_LINK_INCORRECT,
                    link.logShort() + " can not detect link direction for " + field.getTwinClass().logShort());
        boolean forward = direction == LinkService.LinkDirection.forward;
        // one twin matches the join several times when the link allows several rows on its side:
        // forward join — per src-side row, backward join — per dst-side row
        boolean distinct = forward ? !link.getType().isUniqForSrcTwin() : !link.getType().isUniqForDstTwin();
        String collection = forward ? TwinEntity.Fields.linksBySrcTwinIdSpecOnly : TwinEntity.Fields.linksByDstTwinIdSpecOnly;
        String attribute = forward ? TwinLinkEntity.Fields.dstTwinId : TwinLinkEntity.Fields.srcTwinId;
        UUID linkId = link.getId();
        return new GroupExpressionProvider<>() {
            @Override
            public Expression<?> apply(Root<TwinEntity> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
                Join<TwinEntity, TwinLinkEntity> linkJoin = root.join(collection, JoinType.LEFT);
                linkJoin.on(cb.equal(linkJoin.get(TwinLinkEntity.Fields.linkId), linkId));
                return linkJoin.get(attribute);
            }

            @Override
            public boolean isDistinctGroup() {
                return distinct;
            }
        };
    }

    @Override
    public Class<?> getReferencedEntityType() {
        return TwinEntity.class;
    }
}
