package org.twins.core.featurer.fieldtyper;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.util.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.twins.core.dao.specifications.twin.TwinSpecification;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.search.TwinFieldValueSearchNumeric;
import org.twins.core.exception.ErrorCodeTwins;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Properties;
import java.util.UUID;

/**
 * Numeric range search for on-fly calculated sums. The compared value is the same
 * number the list shows: a missing aggregate is 0.
 */
final class CalculatedNumericSearch {

    private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder().build();

    private CalculatedNumericSearch() {
    }

    static Specification<TwinEntity> sumByLink(TwinFieldValueSearchNumeric search, Properties properties) {
        boolean srcElseDst = FieldTyperCalcByLink.srcElseDst.extract(properties);
        String statusIds = ids(FieldTyperCalcByLink.linkedTwinInStatusIdSet.extract(properties));
        String classIds = ids(FieldTyperCalcByLink.linkedTwinOfClassIds.extract(properties));
        String fieldIds = ids(FieldTyperCalcSumByLink.fieldIds.extract(properties));
        String linkIds = ids(FieldTyperCalcByLink.linkIds.extract(properties));
        boolean statusExclude = FieldTyperCalcByLink.statusExclude.extract(properties);
        return TwinSpecification.checkCalculatedNumeric(search, (root, query, cb) -> cb.function(
                "twin_field_calc_sum_by_link_value",
                BigDecimal.class,
                root.get(TwinEntity.Fields.id),
                cb.literal(srcElseDst),
                cb.literal(statusIds),
                cb.literal(classIds),
                cb.literal(fieldIds),
                cb.literal(linkIds),
                cb.literal(statusExclude)
        ));
    }

    static Specification<TwinEntity> sumByLinkFlavor(TwinFieldValueSearchNumeric search, Properties properties) throws ServiceException {
        String flavorMap;
        try {
            flavorMap = OBJECT_MAPPER.writeValueAsString(FieldTyperCalcSumByLinkWithTwinType.fieldIdByTwinFlavorId.extract(properties));
        } catch (Exception e) {
            throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_INCORRECT,
                    "Error serializing fieldIdByTwinFlavorId map: " + e.getMessage(), e);
        }
        String linkIds = ids(FieldTyperCalcByLink.linkIds.extract(properties));
        boolean srcElseDst = FieldTyperCalcByLink.srcElseDst.extract(properties);
        String statusIds = ids(FieldTyperCalcByLink.linkedTwinInStatusIdSet.extract(properties));
        String classIds = ids(FieldTyperCalcByLink.linkedTwinOfClassIds.extract(properties));
        boolean statusExclude = FieldTyperCalcByLink.statusExclude.extract(properties);
        boolean skipIfNotFound = FieldTyperCalcSumByLinkWithTwinType.skipIfNotFound.extract(properties);
        return TwinSpecification.checkCalculatedNumeric(search, (root, query, cb) -> cb.function(
                "twin_field_calc_sum_by_link_flavor_value",
                BigDecimal.class,
                root.get(TwinEntity.Fields.id),
                cb.literal(linkIds),
                cb.literal(flavorMap),
                cb.literal(srcElseDst),
                cb.literal(statusIds),
                cb.literal(classIds),
                cb.literal(statusExclude),
                cb.literal(skipIfNotFound)
        ));
    }

    static Specification<TwinEntity> sumChildrenOfLinked(TwinFieldValueSearchNumeric search, Properties properties) {
        boolean srcElseDst = FieldTyperCalcByLink.srcElseDst.extract(properties);
        String linkedStatusIds = ids(FieldTyperCalcByLink.linkedTwinInStatusIdSet.extract(properties));
        String linkedClassIds = ids(FieldTyperCalcByLink.linkedTwinOfClassIds.extract(properties));
        boolean linkedStatusExclude = FieldTyperCalcByLink.statusExclude.extract(properties);
        String linkIds = ids(FieldTyperCalcByLink.linkIds.extract(properties));
        String childrenClassIds = ids(FieldTyperCalcSumChildrenOfLinked.childrenTwinOfClassIds.extract(properties));
        String childrenStatusIds = ids(FieldTyperCalcSumChildrenOfLinked.childrenTwinInStatusIds.extract(properties));
        boolean childrenStatusExclude = FieldTyperCalcSumChildrenOfLinked.childrenStatusExclude.extract(properties);
        String fieldIds = ids(FieldTyperCalcSumChildrenOfLinked.fieldIds.extract(properties));
        return TwinSpecification.checkCalculatedNumeric(search, (root, query, cb) -> cb.function(
                "twin_field_calc_sum_children_of_linked_value",
                BigDecimal.class,
                root.get(TwinEntity.Fields.id),
                cb.literal(srcElseDst),
                cb.literal(linkedStatusIds),
                cb.literal(linkedClassIds),
                cb.literal(linkedStatusExclude),
                cb.literal(linkIds),
                cb.literal(childrenClassIds),
                cb.literal(childrenStatusIds),
                cb.literal(childrenStatusExclude),
                cb.literal(fieldIds)
        ));
    }

    private static String ids(Collection<UUID> values) {
        return StringUtils.collectionToString(values);
    }
}
