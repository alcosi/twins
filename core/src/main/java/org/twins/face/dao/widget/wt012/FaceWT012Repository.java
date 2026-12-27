package org.twins.face.dao.widget.wt012;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.UUID;

public interface FaceWT012Repository extends CrudRepository<FaceWT012Entity, UUID>, JpaSpecificationExecutor<FaceWT012Entity> {
    List<FaceWT012Entity> findByFaceId(UUID of);
}
