package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twin.TwinStatusSearchEntity;

@Data
@Accessors(chain = true)
public class TwinStatusSearchConfigSave {
    private TwinStatusSearchEntity twinStatusSearchConfig;
}
