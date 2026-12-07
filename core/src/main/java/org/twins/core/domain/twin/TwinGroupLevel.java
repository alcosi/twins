package org.twins.core.domain.twin;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.cambium.common.exception.ServiceException;
import org.twins.core.dao.datalist.DataListOptionEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassFieldEntity;
import org.twins.core.dao.user.UserEntity;
import org.twins.core.domain.search.TwinGroupField;
import org.twins.core.enums.SortDirection;
import org.twins.core.enums.sort.GroupSort;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.fieldtyper.value.*;

import java.util.*;

/**
 * One grouping level of the grouped twin search: a {@link TwinGroupField} (the field id, with the
 * metadata batch-filled by TwinGroupedSearchService.resolveLevels) plus the level's own sort config.
 */
@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class TwinGroupLevel extends TwinGroupField {
    private GroupSort sort;
    private SortDirection direction;

    @Override
    public TwinGroupLevel setTwinClassFieldId(UUID twinClassFieldId) {
        super.setTwinClassFieldId(twinClassFieldId);
        return this;
    }

    @Override
    public TwinGroupLevel setTwinClassField(TwinClassFieldEntity twinClassField) {
        super.setTwinClassField(twinClassField);
        return this;
    }

    /**
     * The group keys of one twin at this level, read from the level field's current value
     * (TwinFieldService.getFieldValue — base and dynamic fields alike): a single value (the scalar
     * keys, the typed empty value = the empty group), or several single-key values for multi-value
     * fields (datalist, link, user) — then the twin lands in every branch.
     */
    public Collection<FieldValueSingle> extractKeys(FieldValue value) throws ServiceException {
        if (value instanceof FieldValueLink link) {
            // the key is the far twin; a backward link field has empty values
            // (backward loading is disabled platform-wide) and groups under the empty key
            Map<UUID, FieldValueSingle> keys = new LinkedHashMap<>();
            for (TwinEntity end : link.getItemsOrEmpty()) {
                if (end != null && end.getId() != null && !keys.containsKey(end.getId())) {
                    keys.put(end.getId(), new FieldValueLinkSingle(getTwinClassField()).setValue(end));
                }
            }
            return keys.isEmpty() ? List.of(new FieldValueLinkSingle(getTwinClassField())) : List.copyOf(keys.values());
        }
        if (value instanceof FieldValueSelect select) {
            Map<UUID, FieldValueSingle> keys = new LinkedHashMap<>();
            for (DataListOptionEntity option : select.getItemsOrEmpty()) {
                if (option != null && option.getId() != null && !keys.containsKey(option.getId())) {
                    keys.put(option.getId(), new FieldValueSelectSingle(getTwinClassField()).setValue(option));
                }
            }
            return keys.isEmpty() ? List.of(new FieldValueSelectSingle(getTwinClassField())) : List.copyOf(keys.values());
        }
        if (value instanceof FieldValueUser user) {
            // multi-user splits exactly like datalist and link: every user is a key of its own
            Map<UUID, FieldValueSingle> keys = new LinkedHashMap<>();
            for (UserEntity u : user.getItems()) {
                if (u != null && u.getId() != null && !keys.containsKey(u.getId())) {
                    keys.put(u.getId(), new FieldValueUserSingle(getTwinClassField()).setValue(u));
                }
            }
            return keys.isEmpty() ? List.of(new FieldValueUserSingle(getTwinClassField())) : List.copyOf(keys.values());
        }
        if (value instanceof FieldValueSingle scalar) {
            // simple values and dates; an undefined value is the empty key of its type (null scalar);
            // a decimal also lands here as FieldValueText: the typer formats it to a canonical
            // string ("0.00"), so the string itself is a stable group key
            return List.of(scalar);
        }
        throw new ServiceException(ErrorCodeTwins.TWIN_SEARCH_CONFIG_INCORRECT,
                "Field " + getTwinClassFieldId() + " is not countable");
    }
}
