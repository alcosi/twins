package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.search.TwinSearchEntity;

@Data
@Accessors(chain = true)
public class TwinSearchConfigSave {
    private TwinSearchEntity twinSearchConfig;
}
