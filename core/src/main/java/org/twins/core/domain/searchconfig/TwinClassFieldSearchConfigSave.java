package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassFieldSearchEntity;

@Data
@Accessors(chain = true)
public class TwinClassFieldSearchConfigSave {
    private TwinClassFieldSearchEntity twinClassFieldSearchConfig;
}
