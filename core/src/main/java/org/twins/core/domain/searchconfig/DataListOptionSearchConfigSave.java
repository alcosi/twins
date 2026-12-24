package org.twins.core.domain.searchconfig;

import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dao.datalist.DataListOptionSearchEntity;

@Data
@Accessors(chain = true)
public class DataListOptionSearchConfigSave {
    private DataListOptionSearchEntity dataListOptionSearchConfig;
}
