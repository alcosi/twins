package org.twins.face.domain.widget.wt006;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.domain.face.FaceConfigRoot;
import org.twins.face.dao.widget.wt006.FaceWT006Entity;

import java.util.List;
import java.util.Map;

/**
 * A WT006 field view/edit widget resolved for the current request context — the source object of
 * {@code FaceConfigWT006Mapper} and {@code FaceConfigWT006v2Mapper}, assembled per request by
 * {@code FaceWT006Service.getConfig}: the pointed config row with its field rows — everything the mapping reads.
 * The config row itself ({@code config}) is a cacheable entity; the fields are resolved by the field search of
 * the widget against the target twin (found whatever the twin show mode of the request says), with the editable
 * flag of every field applied. The search params of the field search travel alongside — the FE re-sends the map
 * as the search params without assembling anything itself.
 */
@Data
@Accessors(chain = true)
public class FaceWT006Config implements FaceConfigRoot<FaceWT006Entity>, FaceConfigPointed<FaceWT006Entity> {
    private TwinEntity targetTwin;
    private FaceWT006Entity configEntity;
    private Map<String, String> twinClassFieldSearchParams;
    /**
     * The fields of the widget: the rows the field search of the widget returned for the target twin, each with
     * its editable flag and order. A field row carries no request data of its own beyond what it already wraps.
     * Empty when the search returned nothing.
     */
    private List<FaceWT006TwinClassField> fields;
}
