package org.twins.core.featurer.worklog.sorter;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.worklog.WorklogEntity;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Properties;
import java.util.function.Function;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_1401,
        name = "Unsorted",
        description = "")
public class WorklogSorterStub extends WorklogSorter {

    @Override
    public Function<Specification<WorklogEntity>, Specification<WorklogEntity>> createSort(Properties properties) throws ServiceException {
        return null;
    }
}
