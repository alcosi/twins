package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001CreateFormFieldRepository extends CrudRepository<FaceWT001CreateFormFieldEntity, UUID>, JpaSpecificationExecutor<FaceWT001CreateFormFieldEntity> {
    List<FaceWT001CreateFormFieldEntity> findByFaceWT001CreateFormIdAndActiveTrue(UUID id);

    List<FaceWT001CreateFormFieldEntity> findByFaceWT001CreateFormIdInAndActiveTrue(Set<UUID> idSet);
}
