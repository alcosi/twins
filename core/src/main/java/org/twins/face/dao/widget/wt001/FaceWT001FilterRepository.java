package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001FilterRepository extends CrudRepository<FaceWT001FilterEntity, UUID>, JpaSpecificationExecutor<FaceWT001FilterEntity> {
    List<FaceWT001FilterEntity> findByFaceWT001IdAndActiveTrue(UUID id);

    List<FaceWT001FilterEntity> findByFaceWT001IdInAndActiveTrue(Set<UUID> idSet);

    boolean existsByParentFaceFilterId(UUID parentFaceFilterId);
}
