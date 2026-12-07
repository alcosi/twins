package org.twins.face.dao.navbar.nb001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface FaceNB001BreadcrumbsRepository extends CrudRepository<FaceNB001BreadcrumbsEntity, UUID>, JpaSpecificationExecutor<FaceNB001BreadcrumbsEntity> {
    List<FaceNB001BreadcrumbsEntity> findByFaceId(UUID faceId);
}
