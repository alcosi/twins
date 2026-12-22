package org.twins.face.dao.widget.wt001;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FaceWT001CreateFormRepository extends CrudRepository<FaceWT001CreateFormEntity, UUID>, JpaSpecificationExecutor<FaceWT001CreateFormEntity> {
    List<FaceWT001CreateFormEntity> findByFaceWT001IdAndActiveTrue(UUID id);

    /**
     * ALL create forms of the widgets - the top-level forms and the chain forms alike (the chain binding is a
     * column of the field, chain_face_wt001_create_form_id; a form can be both): one query is enough for the
     * whole render, the chain form of a field is then linked onto it from the loaded forms
     * (FaceWT001CreateFormService.collectChainCreateForms).
     */
    List<FaceWT001CreateFormEntity> findByFaceWT001IdInAndActiveTrue(Set<UUID> idSet);
}
