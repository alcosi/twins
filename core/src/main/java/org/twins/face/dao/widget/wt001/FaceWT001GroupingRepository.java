package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001GroupingRepository extends CrudRepository<FaceWT001GroupingEntity, UUID>, JpaSpecificationExecutor<FaceWT001GroupingEntity> {
    List<FaceWT001GroupingEntity> findByFaceWT001IdAndActiveTrue(UUID id);

    List<FaceWT001GroupingEntity> findByFaceWT001IdInAndActiveTrue(Set<UUID> idSet);
}
