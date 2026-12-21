package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001FilterRepository extends CrudRepository<FaceWT001FilterFormFieldEntity, UUID>, JpaSpecificationExecutor<FaceWT001FilterFormFieldEntity> {
    List<FaceWT001FilterFormFieldEntity> findByFaceWT001FilterFormIdAndActiveTrue(UUID id);

    List<FaceWT001FilterFormFieldEntity> findByFaceWT001FilterFormIdInAndActiveTrue(Set<UUID> idSet);
}
