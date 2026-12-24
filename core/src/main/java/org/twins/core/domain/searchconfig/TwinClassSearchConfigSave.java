package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.twinclass.TwinClassSearchEntity;

@Data
@Accessors(chain = true)
public class TwinClassSearchConfigSave {
    private TwinClassSearchEntity twinClassSearchConfig;
}
