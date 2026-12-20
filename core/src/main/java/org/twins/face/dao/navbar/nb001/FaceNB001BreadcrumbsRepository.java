package org.twins.face.dao.navbar.nb001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface FaceNB001BreadcrumbsRepository extends CrudRepository<FaceNB001BreadcrumbsEntity, UUID>, JpaSpecificationExecutor<FaceNB001BreadcrumbsEntity> {
    List<FaceNB001BreadcrumbsEntity> findByFaceNB001IdAndActiveTrue(UUID faceNB001Id);

    List<FaceNB001BreadcrumbsEntity> findByFaceNB001IdInAndActiveTrue(Set<UUID> faceNB001Ids);
}
