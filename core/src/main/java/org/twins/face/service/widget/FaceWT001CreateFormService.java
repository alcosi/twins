package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.holder.EntityRequestCacheHolder;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.face.FaceTwinPointerService;
import org.twins.core.service.twin.TwinHeadService;
import org.twins.core.service.twin.TwinService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.core.service.twinpointer.TwinPointerService;
import org.twins.face.dao.widget.wt001.*;

import java.util.*;
import java.util.function.Function;

/**
 * WT001 create forms ({@code face_wt001_create_form}): the owner of everything concerning the create forms of a
 * WT001 widget at the form level — loading the collection into the widget config (all forms of the widget in one
 * query, top-level and chain forms alike), the fields kit of a form, the chain form binding of a field
 * ({@code chain_face_wt001_create_form_field_id}) and the request-dependent form data for mapping (twin class,
 * head twin, draft twin). The field-level data of the draft twin (editability, presets) belongs to
 * {@link FaceWT001CreateFormFieldService}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormService extends FaceMultiVariantsService<FaceWT001CreateFormEntity> {
    /**
     * Request cache prefix (FaceWT001CreateFormEntity namespace) for the draft twin of a create form resolved for the current request.
     */
    private static final String DATA_CACHE_PREFIX = "data:";

    private final FaceWT001CreateFormRepository faceWT001CreateFormRepository;
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final TwinClassService twinClassService;
    private final TwinPointerService twinPointerService;
    private final FaceTwinPointerService faceTwinPointerService;
    private final TwinService twinService;
    private final FeaturerService featurerService;
    private final AuthService authService;

    @Override
    public CrudRepository<FaceWT001CreateFormEntity, UUID> entityRepository() {
        return faceWT001CreateFormRepository;
    }

    @Override
    public Function<FaceWT001CreateFormEntity, UUID> entityGetIdFunction() {
        return FaceWT001CreateFormEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001CreateFormEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001CreateFormEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001CreateFormEntity> getVariants(UUID faceWT001Id) {
        return faceWT001CreateFormRepository.findByFaceWT001IdAndActiveTrue(faceWT001Id);
    }

    public void loadCreateForms(FaceWT001Entity src) {
        loadCreateForms(Collections.singletonList(src));
    }

    /**
     * Loads ALL create forms of the widgets in one query — the top-level forms and the chain forms alike (the
     * chain binding is a column of the form, {@code chain_face_wt001_create_form_field_id}) — and builds the
     * {@code rootCreateForms} rendering view ({@link #collectRootCreateForms}). The chain forms are linked onto
     * the fields' {@code chainCreateForm} transient from these rows ({@link #collectChainCreateForms}).
     */
    public void loadCreateForms(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getCreateForms,
                FaceWT001Entity::setCreateForms,
                faceWT001CreateFormRepository::findByFaceWT001IdInAndActiveTrue,
                FaceWT001CreateFormEntity::getId,
                FaceWT001CreateFormEntity::getFaceWT001Id,
                FaceWT001CreateFormEntity::setFaceWT001);
        collectRootCreateForms(srcList);
    }

    /**
     * Puts the chain roots into the {@code rootCreateForms} kit ({@code chain_face_wt001_create_form_field_id}
     * is null) — the rendering view of the create forms; the chain forms arrive nested into the field DTOs they
     * are bound to ({@link #collectChainCreateForms}). Idempotent: widgets with an already built view or a
     * not-yet-loaded kit are skipped.
     */
    public void collectRootCreateForms(Collection<FaceWT001Entity> srcList) {
        for (FaceWT001Entity widget : srcList) {
            if (widget.getRootCreateForms() != null || widget.getCreateForms() == null)
                continue;
            List<FaceWT001CreateFormEntity> rootForms = new ArrayList<>();
            for (FaceWT001CreateFormEntity form : widget.getCreateForms().getCollection())
                if (form.getChainFaceWT001CreateFormFieldId() == null)
                    rootForms.add(form);
            widget.setRootCreateForms(new Kit<>(rootForms, FaceWT001CreateFormEntity::getId));
        }
    }

    public void loadFields(FaceWT001CreateFormEntity src) {
        loadFields(Collections.singletonList(src));
    }

    /**
     * Loads the fields kits of the forms and links the chain create form of every just-loaded field
     * ({@link #collectChainCreateForms}) — the mapper then reads the {@code chainCreateForm} transient of a
     * field directly, with no per-field lookup.
     */
    public void loadFields(Collection<FaceWT001CreateFormEntity> srcList) {
        loadKit(srcList,
                FaceWT001CreateFormEntity::getId,
                FaceWT001CreateFormEntity::getFields,
                FaceWT001CreateFormEntity::setFields,
                faceWT001CreateFormFieldRepository::findByFaceWT001CreateFormIdInAndActiveTrue,
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::setFaceWT001CreateForm);
        collectChainCreateForms(srcList);
    }

    /**
     * Links the chain create forms of the given forms' fields onto them (the {@code chainFilter} pattern of the
     * filters): every form gets its {@code chainFormByFieldId} view (its own fields' chain forms, keyed by the
     * form field id) and every field its {@code chainCreateForm} transient — so no per-field lookup is needed
     * at mapping time. The chain forms are the sibling rows of the same widget, reached through the form's
     * {@code faceWT001} back-pointer (the widget kit invariant of {@link #loadCreateForms(Collection)}); a form
     * outside the widget path (no back-pointer) or without a loaded fields kit is skipped. STRICTLY STRUCTURAL:
     * no variant filtering here, the entities can be cached and must carry no request-dependent data — the form
     * mapper runs the twin-context check at mapping time ({@code filterVariant}). Idempotent: a form with an
     * already built view is skipped. The chain graph is loop-free (DB trigger, migration V1.4.xxx.975.01), so
     * the mapper can recurse over the nested chain forms without a depth guard.
     */
    public void collectChainCreateForms(Collection<FaceWT001CreateFormEntity> srcList) {
        for (FaceWT001CreateFormEntity form : srcList) {
            if (form.getChainFormByFieldId() != null || form.getFields() == null)
                continue;
            Map<UUID, FaceWT001CreateFormEntity> ownChainForms = new HashMap<>();
            if (form.getFaceWT001() != null && form.getFaceWT001().getCreateForms() != null) {
                Set<UUID> fieldIds = new HashSet<>();
                for (FaceWT001CreateFormFieldEntity field : form.getFields().getCollection())
                    fieldIds.add(field.getId());
                for (FaceWT001CreateFormEntity siblingForm : form.getFaceWT001().getCreateForms().getCollection()) {
                    UUID chainFieldId = siblingForm.getChainFaceWT001CreateFormFieldId();
                    if (chainFieldId != null && fieldIds.contains(chainFieldId))
                        ownChainForms.put(chainFieldId, siblingForm);
                }
            }
            form.setChainFormByFieldId(ownChainForms);
            for (FaceWT001CreateFormFieldEntity field : form.getFields().getCollection())
                field.setChainCreateForm(ownChainForms.get(field.getId()));
        }
    }

    public void loadTwinClasses(FaceWT001CreateFormEntity src) throws ServiceException {
        loadTwinClasses(Collections.singletonList(src));
    }

    public void loadTwinClasses(Collection<FaceWT001CreateFormEntity> srcCollection) throws ServiceException {
        twinClassService.load(srcCollection,
                FaceWT001CreateFormEntity::getTwinClassId,
                FaceWT001CreateFormEntity::getTwinClass,
                FaceWT001CreateFormEntity::setTwinClass);
    }

    public void loadHeadTwinPointers(FaceWT001CreateFormEntity src) throws ServiceException {
        loadHeadTwinPointers(Collections.singletonList(src));
    }

    public void loadHeadTwinPointers(Collection<FaceWT001CreateFormEntity> srcCollection) throws ServiceException {
        twinPointerService.load(srcCollection,
                FaceWT001CreateFormEntity::getHeadTwinPointerId,
                FaceWT001CreateFormEntity::getHeadTwinPointer,
                FaceWT001CreateFormEntity::setHeadTwinPointer);
    }

    public void loadDraftTwin(FaceWT001CreateFormEntity src) throws ServiceException {
        loadDraftTwin(Collections.singletonList(src));
    }

    /**
     * Creates the draft twin for every form of the collection that has none yet in this request
     * (idempotent — both conversion paths of the mapper call it).
     */
    public void loadDraftTwin(Collection<FaceWT001CreateFormEntity> srcCollection) throws ServiceException {
        List<FaceWT001CreateFormEntity> pendingForms = new ArrayList<>();
        for (FaceWT001CreateFormEntity form : srcCollection) {
            if (getCreateFormTwinDraft(form) != null)
                continue;
            pendingForms.add(form);
        }
        if (pendingForms.isEmpty())
            return;

        loadTwinClasses(pendingForms);
        for (FaceWT001CreateFormEntity form : pendingForms) {
            EntityRequestCacheHolder.put(FaceWT001CreateFormEntity.class, DATA_CACHE_PREFIX + form.getId(),
                    newDraftTwin(form));
        }
    }

    /**
     * Transient twin the create form data is evaluated on — the same state a twin has in the create flow
     * right before its edit-permission checks ({@code TwinService.createTwins}: class loaded, head set).
     * A draft without a head takes the permission schema detected for the current user (same as
     * {@code TwinService.setHeadSafe} on create): the permissions are already loaded here — every face view
     * controller is guarded with {@code @ProtectedBy}, and its check loads them before the mapping starts.
     */
    private TwinEntity newDraftTwin(FaceWT001CreateFormEntity form) throws ServiceException {
        TwinClassEntity twinClass = form.getTwinClass();
        TwinEntity draft = new TwinEntity()
                .setId(UuidUtils.generate()) // loadFieldEditability keys its result by twin id
                .setTwinClassId(form.getTwinClassId())
                .setTwinClass(twinClass)
                .setCreateElseUpdate(true);
        TwinEntity headTwin = form.getHeadTwinPointerId() != null
                ? faceTwinPointerService.getPointer(form.getHeadTwinPointerId()) : null;
        if (twinClass.getHeadTwinClassId() != null && headTwin != null) {
            TwinHeadService.setHead(draft, headTwin);
        } else {
            draft.setPermissionSchemaId(authService.getApiUser().getUser().getDetectedPermissionSchemaId());
        }
        return draft;
    }

    private TwinEntity getCreateFormTwinDraft(FaceWT001CreateFormEntity form) {
        return EntityRequestCacheHolder.get(FaceWT001CreateFormEntity.class, DATA_CACHE_PREFIX + form.getId());
    }

    /**
     * Draft twin of the form loaded by {@link #loadDraftTwin(Collection)} in this request. Throws when it was
     * not loaded: the form level (the create form mapper, or the field service on behalf of the fields) always
     * loads the draft before reading it.
     */
    public TwinEntity getCreateFormTwinDraftSafe(FaceWT001CreateFormEntity form) throws ServiceException {
        TwinEntity twin = getCreateFormTwinDraft(form);
        if (twin == null)
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION,
                    "create form draft twin is not resolved in this request for " + form.logShort());
        return twin;
    }

    /**
     * Twin to send as {@code headTwinId} on create — the twin of the form head pointer; null when the form has
     * no pointer, the pointer resolves to no twin or the form class requires no head.
     */
    public TwinEntity getCreateFormHeadTwin(FaceWT001CreateFormEntity form) throws ServiceException {
        return getCreateFormTwinDraftSafe(form).getHeadTwin();
    }

}
