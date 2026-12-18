package org.twins.core.domain.resource;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.HashMap;
import java.util.UUID;

/**
 * Batch update item for storage. Null fields keep the current entity values;
 * a null or empty params map keeps the current params. A non-empty params map
 * replaces all non-secret params; absent encrypted (secret) keys retain their
 * current stored values — the read path strips them, so clients cannot echo them
 * back. The merged map is validated against the current storager featurer.
 * The storager featurer is immutable (params are featurer-specific — a featurer
 * change means a new storage); only description and params are updatable.
 */
@Data
@Accessors(chain = true)
public class StorageUpdate {
    private UUID id;
    private String description;
    private HashMap<String, String> storagerParams;
}
