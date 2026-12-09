package org.twins.core.domain.comment;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;

/**
 * Batch create item for a configured search (comment_search header).
 * The sorter featurer must resolve to a CommentSorter; params are featurer-specific
 * hstore values. Predicates are managed via the dedicated predicate API.
 */
@Data
@Accessors(chain = true)
public class CommentSearchConfigCreate {
    private String name;
    private Boolean forceSorting;
    private Integer sorterFeaturerId;
    private HashMap<String, String> sorterParams;
}
