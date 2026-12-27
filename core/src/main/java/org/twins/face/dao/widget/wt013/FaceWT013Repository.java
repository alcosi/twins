package org.twins.face.dao.widget.wt013;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FaceWT013Repository extends CrudRepository<FaceWT013Entity, UUID>, JpaSpecificationExecutor<FaceWT013Entity> {
    List<FaceWT013Entity> findByFaceId(UUID of);
}
