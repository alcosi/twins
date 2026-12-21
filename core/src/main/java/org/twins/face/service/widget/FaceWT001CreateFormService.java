package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.UuidUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twinclass.TwinClassService;
import org.twins.face.dao.widget.wt001.*;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001CreateFormFieldConfig;

import java.util.*;
import java.util.function.Function;

/**
 * WT001 create forms ({@code face_wt001_create_form}): the owner of everything concerning the create forms of a
 * WT001 widget at the form level — loading the collection into the widget config (all forms of the widget in one
 * query, top-level and chain forms alike), the fields kit of a form, the chain form binding of a field
 * ({@code chain_face_wt001_create_form_field_id}) and the create form configs resolved for the request
 * ({@link #getCreateFormConfigs} — the model the create form mapper converts: the form row with its draft
 * twin and its field rows). The field-level data of the draft twin (editability, presets, the head) belongs to
 * {@link FaceWT001CreateFormFieldService}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormService extends FaceMultiVariantsService<FaceWT001CreateFormEntity> {
    private final FaceWT001CreateFormRepository faceWT001CreateFormRepository;
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;
    private final TwinClassService twinClassService;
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
     * ({@link #collectChainCreateForms}) — the form service then reads the {@code chainCreateForm} transient
     * of a field directly, with no per-field lookup.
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
     * service runs the twin-context check when it assembles the create form configs ({@code filterVariant}).
     * Idempotent: a form with an already built view is skipped. The chain graph is loop-free (DB trigger,
     * migration V1.4.xxx.975.01), so the nested chain forms are resolved recursively without a depth guard.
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

    /**
     * Resolves the create forms of the widget for the current request context — the model the create form
     * mapper converts. The chain roots valid for the twin, sorted by order (the {@code rootCreateForms} view of
     * {@link #loadCreateForms}); the chain create form of a rendered field row is resolved the same way and
     * nested into the field config.
     */
    public List<FaceWT001CreateFormConfig> getCreateFormConfigs(FaceWT001Entity widget) throws ServiceException {
        loadCreateForms(widget);
        return createFormConfigs(filterVariantsSorted(widget.getRootCreateForms()));
    }

    /**
     * Resolves the given forms, all of them in one batch: the twin class and the draft twin of every form,
     * then the field-level data of the drafts ({@link FaceWT001CreateFormFieldService#loadDraftTwinFields}),
     * then the chain create form of every field row — a structural link on the cacheable field row, the twin
     * context is checked here. The chain roots of a widget arrive together; a chain create form arrives on
     * its own, from the field row it is bound to. The chain graph is loop-free (DB trigger, migration
     * V1.4.xxx.975.01), so the recursion needs no depth guard.
     */
    private List<FaceWT001CreateFormConfig> createFormConfigs(List<FaceWT001CreateFormEntity> forms) throws ServiceException {
        if (forms.isEmpty())
            return new ArrayList<>();
        loadTwinClasses(forms);
        loadFields(forms);
        List<FaceWT001CreateFormConfig> formConfigs = new ArrayList<>(forms.size());
        for (FaceWT001CreateFormEntity form : forms)
            formConfigs.add(new FaceWT001CreateFormConfig().setConfig(form).setDraftTwin(newDraftTwin(form)));
        faceWT001CreateFormFieldService.loadDraftTwinFields(formConfigs);
        for (FaceWT001CreateFormConfig formConfig : formConfigs)
            for (FaceWT001CreateFormFieldConfig fieldConfig : formConfig.getFields()) {
                FaceWT001CreateFormEntity chainForm = filterVariant(fieldConfig.getConfig().getChainCreateForm());
                if (chainForm != null)
                    fieldConfig.setChainCreateForm(createFormConfigs(List.of(chainForm)).getFirst());
            }
        return formConfigs;
    }

    /**
     * Transient twin the create form data is evaluated on — the same state a twin has in the create flow
     * right before its edit-permission checks ({@code TwinService.createTwins}: class loaded). The head,
     * when the form configures one, arrives with the head field row's preset
     * ({@code FaceWT001CreateFormFieldService.loadDraftTwinFields} — {@code TwinHeadService.setHead} switches
     * the draft to the head's permission schema); a draft without a head takes the permission schema
     * detected for the current user (same as {@code TwinService.setHeadSafe} on create): the permissions
     * are already loaded here — every face view controller is guarded with {@code @ProtectedBy}, and its
     * check loads them before the mapping starts.
     */
    private TwinEntity newDraftTwin(FaceWT001CreateFormEntity form) throws ServiceException {
        return new TwinEntity()
                .setId(UuidUtils.generate()) // loadFieldEditability keys its result by twin id
                .setTwinClassId(form.getTwinClassId())
                .setTwinClass(form.getTwinClass())
                .setCreateElseUpdate(true)
                .setPermissionSchemaId(authService.getApiUser().getUser().getDetectedPermissionSchemaId());
    }

}
