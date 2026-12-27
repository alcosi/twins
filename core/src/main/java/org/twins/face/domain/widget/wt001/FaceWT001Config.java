package org.twins.face.domain.widget.wt001;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt001.FaceWT001ColumnEntity;
import org.twins.face.dao.widget.wt001.FaceWT001Entity;
import org.twins.face.dao.widget.wt001.FaceWT001GroupingEntity;

import java.util.List;
import java.util.Map;

/**
 * A WT001 table widget resolved for the current request context — the source object of
 * {@code FaceConfigWT001Mapper}, assembled per request by {@code FaceWT001Service.getConfig}: the pointed config row
 * with its search params, its columns, its groupings, its filter forms and its create forms — everything the
 * mapping reads, valid for the twin. The config row itself ({@link #config}) is a cacheable entity and carries no
 * request-dependent data; everything else is resolved by the same assembly.
 */
@Data
@Accessors(chain = true)
public class FaceWT001Config implements FaceConfigRoot<FaceWT001Entity>, FaceConfigPointed<FaceWT001Entity> {
    private TwinEntity targetTwin;
    private FaceWT001Entity configEntity;
    /**
     * Named search params collected from the search context of the widget ({@code face_wt001.search_context_id})
     * for the current twin. Null when the widget has no search context; empty when the context collected nothing.
     */
    private Map<String, String> searchParams;

    /**
     * The columns valid for the twin, sorted by order. A column row carries no request data of its own, so the rows
     * stay plain entities. Empty when the widget has none.
     */
    private List<FaceWT001ColumnEntity> columns;

    /**
     * The groupings valid for the twin, sorted by order — plain rows, like the columns. Empty when the widget has
     * none.
     */
    private List<FaceWT001GroupingEntity> groupings;

    /**
     * The root filter forms valid for the twin, sorted by order — each with its field rows valid for the twin and
     * the chain filter forms of the fields. A form that is no root is reached only as the chain filter form of the
     * field it is bound to. Empty when the widget has none.
     */
    private List<FaceWT001FilterFormConfig> filterForms;

    /**
     * The root create forms valid for the twin, sorted by order — each with its field rows (the effective mode and
     * the preset of every field) and the chain forms of the fields. A form that is no root is reached only as the
     * chain create form of the field it is bound to. Empty when the widget has none.
     */
    private List<FaceWT001CreateFormConfig> createForms;
}
