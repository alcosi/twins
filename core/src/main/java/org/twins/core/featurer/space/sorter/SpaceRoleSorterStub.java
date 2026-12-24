package org.twins.core.featurer.space.sorter;

import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.featurer.annotations.Featurer;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.twins.core.dao.space.SpaceRoleEntity;
import org.twins.core.featurer.FeaturerTwins;

import java.util.Properties;
import java.util.function.Function;

@Slf4j
@Component
@Featurer(id = FeaturerTwins.ID_6601,
        name = "Unsorted",
        description = "")
public class SpaceRoleSorterStub extends SpaceRoleSorter {

    @Override
    public Function<Specification<SpaceRoleEntity>, Specification<SpaceRoleEntity>> createSort(Properties properties) throws ServiceException {
        return null;
    }
}
