package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001FilterFormRepository extends CrudRepository<FaceWT001FilterFormEntity, UUID>, JpaSpecificationExecutor<FaceWT001FilterFormEntity> {
    List<FaceWT001FilterFormEntity> findByFaceWT001IdAndActiveTrue(UUID id);

    /**
     * ALL filter forms of the widgets - the top-level forms and the chain forms alike (the chain
     * binding is a column of the form). One query is enough for the whole render; the chain form
     * of a field is linked onto it from the loaded forms.
     */
    List<FaceWT001FilterFormEntity> findByFaceWT001IdInAndActiveTrue(Set<UUID> idSet);

    boolean existsByChainFaceWT001FilterFormFieldId(UUID chainFaceWT001FilterFormFieldId);
}
