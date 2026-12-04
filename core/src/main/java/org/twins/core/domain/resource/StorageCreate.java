package org.twins.core.domain.resource;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;

/**
 * Batch create item for storage. The storager featurer is validated against the
 * {@code Storager} featurer type on save; params are featurer-specific hstore values.
 */
@Data
@Accessors(chain = true)
public class StorageCreate {
    private String description;
    private Integer storagerFeaturerId;
    private HashMap<String, String> storagerParams;
}
