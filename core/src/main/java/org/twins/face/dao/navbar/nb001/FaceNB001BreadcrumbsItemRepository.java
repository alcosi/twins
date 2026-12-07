package org.twins.face.dao.navbar.nb001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;

@Repository
public interface FaceNB001BreadcrumbsItemRepository extends CrudRepository<FaceNB001BreadcrumbsItemEntity, UUID>, JpaSpecificationExecutor<FaceNB001BreadcrumbsItemEntity> {
    Collection<FaceNB001BreadcrumbsItemEntity> findAllByFaceNB001BreadcrumbsIdInOrderByOrderAsc(Set<UUID> faceNB001BreadcrumbsIds);
}
