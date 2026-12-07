package org.twins.face.dao.navbar.nb001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

@Repository
public interface FaceNB001BreadcrumbsRepository extends CrudRepository<FaceNB001BreadcrumbsEntity, UUID>, JpaSpecificationExecutor<FaceNB001BreadcrumbsEntity> {
    List<FaceNB001BreadcrumbsEntity> findByFaceNB001Id(UUID faceNB001Id);

    List<FaceNB001BreadcrumbsEntity> findByFaceNB001IdIn(Collection<UUID> faceNB001Ids);
}
