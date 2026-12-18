package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.featurer.FeaturerDTOv1;
import org.twins.core.dto.rest.related.RelatedObject;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

/**
 * View DTO of a configured twin-class-field search header (twin_class_field_search) — the config
 * view, NOT the search-criteria DTO ({@link TwinClassFieldSearchDTOv1}). Exposed as a related
 * object so config consumers (MANAGED face mode) can inspect what the attached search does
 * without a separate fetch.
 */
@Data
@Accessors(chain = true)
@Schema(name = "TwinClassFieldSearchConfigV1")
public class TwinClassFieldSearchConfigDTOv1 {
    @Schema(description = "id")
    public UUID id;

    @Schema(description = "search name")
    public String name;

    @Schema(description = "search predicates (finder featurers building the search filter)")
    public List<TwinClassFieldSearchPredicateDTOv1> predicates;

    @Schema(description = "force the configured sorting over client-requested sorts")
    public Boolean forceSorting;

    @Schema(description = "field sorter featurer id")
    @RelatedObject(type = FeaturerDTOv1.class, name = "fieldSorterFeaturer")
    public Integer fieldSorterFeaturerId;

    @Schema(description = "field sorter featurer params")
    public HashMap<String, String> fieldSorterParams;
}
