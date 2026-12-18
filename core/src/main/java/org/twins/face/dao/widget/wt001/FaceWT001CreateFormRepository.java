package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001CreateFormRepository extends CrudRepository<FaceWT001CreateFormEntity, UUID>, JpaSpecificationExecutor<FaceWT001CreateFormEntity> {
    List<FaceWT001CreateFormEntity> findByFaceWT001Id(UUID id);

    List<FaceWT001CreateFormEntity> findByFaceWT001IdIn(Set<UUID> idSet);
}
