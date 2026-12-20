package org.twins.face.dao.navbar.nb001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
public interface FaceNB001BreadcrumbsItemRepository extends CrudRepository<FaceNB001BreadcrumbsItemEntity, UUID>, JpaSpecificationExecutor<FaceNB001BreadcrumbsItemEntity> {
    List<FaceNB001BreadcrumbsItemEntity> findByFaceNB001BreadcrumbsIdAndActiveTrueOrderByOrderAsc(UUID faceNB001BreadcrumbsId);
    List<FaceNB001BreadcrumbsItemEntity> findAllByFaceNB001BreadcrumbsIdInAndActiveTrueOrderByOrderAsc(Set<UUID> faceNB001BreadcrumbsIds);
}
