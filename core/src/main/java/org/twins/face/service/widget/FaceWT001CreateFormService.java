package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.KitUtils;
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

import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

/**
 * WT001 create forms ({@code face_wt001_create_form}): the owner of everything concerning the create forms of a
 * WT001 widget at the form level — loading the collection into the widget config (all forms of the widget in one
 * query, top-level and chain forms alike), the fields kit of a form, the chain form bindings of a field
 * ({@code chain_face_wt001_create_form_id}, {@code chain_face_wt001_filter_form_id} of
 * {@code face_wt001_create_form_field}) and the create form configs resolved for the request
 * ({@link #getCreateFormConfigs} — the model the create form mapper converts: the form row with its draft
 * twin and its field rows). The chain forms of a field are linked structurally together with the fields kit
 * and resolved for the twin together with the configs: the chain create form ({@link #collectChainCreateForms})
 * and the chain filter form — the filter form narrowing the dropdown of the field
 * ({@link #collectChainFilterForms}, resolved by {@code FaceWT001FilterFormService.getFilterFormConfig}). The
 * field-level data of the draft twin (editability, presets, the head) belongs to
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
    private final FaceWT001FilterFormService faceWT001FilterFormService;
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
     * chain binding is a column of the field, {@code chain_face_wt001_create_form_id}) — and builds the
     * {@code rootCreateForms} rendering view ({@link #collectRootCreateForms}). The chain forms are linked onto
     * the fields' {@code chainCreateForm} transient when the fields load ({@link #collectChainCreateForms}).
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
     * Puts the roots into the {@code rootCreateForms} kit ({@code root} is true) — the rendering view of the
     * create forms: the top-level list of the widget. A root can be the chain create form of a field at the
     * same time ({@link #collectChainCreateForms}) — the form then arrives both ways. Idempotent: widgets with
     * an already built view or a not-yet-loaded kit are skipped.
     */
    public void collectRootCreateForms(Collection<FaceWT001Entity> srcList) {
        for (FaceWT001Entity widget : srcList) {
            if (widget.getRootCreateForms() != null || widget.getCreateForms() == null)
                continue;
            List<FaceWT001CreateFormEntity> rootForms = new ArrayList<>();
            for (FaceWT001CreateFormEntity form : widget.getCreateForms().getCollection())
                if (Boolean.TRUE.equals(form.getRoot()))
                    rootForms.add(form);
            widget.setRootCreateForms(new Kit<>(rootForms, FaceWT001CreateFormEntity::getId));
        }
    }

    public void loadFields(FaceWT001CreateFormEntity src) {
        loadFields(Collections.singletonList(src));
    }

    /**
     * Loads the fields kits of the forms and links the chain forms of every just-loaded field
     * ({@link #collectChainCreateForms}, {@link #collectChainFilterForms}) — the form service then reads the
     * {@code chainCreateForm} / {@code chainFilterForm} transient of a field directly, with no per-field lookup.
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
        collectChainFilterForms(srcList);
    }

    /**
     * Links the chain create form of the fields of the given forms onto them ({@code chain_face_wt001_create_form_id}
     * of {@code face_wt001_create_form_field} — the "+ create" affordance of the field). The bound form is a
     * create form of the same widget (a DB rule), so it is taken from the create forms kit of the widget, reached
     * through the form's {@code faceWT001} back-pointer (the widget kit invariant of
     * {@link #loadCreateForms(Collection)}). One form can be the chain form of several fields and a root at the
     * same time. STRICTLY STRUCTURAL: no variant filtering here, the entities can be cached and must carry no
     * request-dependent data — the form service runs the twin-context check when it assembles the create form
     * configs ({@link #createFormConfigs}). A bound form that is not among the active create forms of the widget
     * leaves the field without a chain form, like an unbound one. The chain graph is loop-free (DB trigger,
     * migration V1.4.418.01), so the nested chain forms are resolved recursively without a depth guard.
     * Idempotent: the links are structural and survive on the cached entity — a field that is already linked, or
     * that has no form bound, is not touched again.
     */
    public void collectChainCreateForms(Collection<FaceWT001CreateFormEntity> srcList) {
        for (FaceWT001CreateFormEntity form : srcList) {
            if (form.getFields() == null)
                continue;
            for (FaceWT001CreateFormFieldEntity field : form.getFields().getCollection()) {
                if (field.getChainCreateForm() != null || field.getChainFaceWT001CreateFormId() == null)
                    continue;
                field.setChainCreateForm(KitUtils.getOrNull(form.getFaceWT001(), FaceWT001Entity::getCreateForms, field.getChainFaceWT001CreateFormId()));
            }
        }
    }

    /**
     * Links the filter form bound to the fields of the given forms onto them ({@code chain_face_wt001_filter_form_id}
     * of {@code face_wt001_create_form_field} — the panel narrowing the dropdown of a create form field). The
     * bound form is a filter form of the same widget (a DB rule), so it is taken from the filter forms kit of the
     * widget, reached through the form's {@code faceWT001} back-pointer (the widget kit invariant of
     * {@link #loadCreateForms(Collection)}); the kit is loaded here for a widget it is not loaded for yet.
     * STRICTLY STRUCTURAL: no variant filtering here, the entities can be cached and must carry no
     * request-dependent data — the twin-context check runs when the create form configs are assembled
     * ({@link #createFormConfigs}). A bound form that is not among the active filter forms of the widget leaves
     * the field without a filter form, like an unbound one. Idempotent: the links are structural and survive on
     * the cached entity — a field that is already linked, or that has no form bound, is not touched again.
     */
    public void collectChainFilterForms(Collection<FaceWT001CreateFormEntity> srcList) {
        List<FaceWT001Entity> widgets = new ArrayList<>(srcList.size());
        for (FaceWT001CreateFormEntity form : srcList)
            if (form.getFields() != null && form.getFaceWT001() != null)
                widgets.add(form.getFaceWT001());
        faceWT001FilterFormService.loadFilterForms(widgets);
        for (FaceWT001CreateFormEntity form : srcList) {
            if (form.getFields() == null)
                continue;
            for (FaceWT001CreateFormFieldEntity field : form.getFields().getCollection()) {
                if (field.getChainFilterForm() != null || field.getChainFaceWT001FilterFormId() == null)
                    continue;
                field.setChainFilterForm(KitUtils.getOrNull(form.getFaceWT001(), FaceWT001Entity::getFilterForms, field.getChainFaceWT001FilterFormId()));
            }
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
     * then the chain forms of every field row — the chain create form and the chain filter form, structural
     * links on the cacheable field row; the twin context is checked here. The chain roots of a widget arrive
     * together; a chain create form arrives on its own, from the field row it is bound to. The chain graph is
     * loop-free (DB trigger, migration V1.4.418.01), so the recursion needs no depth guard.
     */
    private List<FaceWT001CreateFormConfig> createFormConfigs(List<FaceWT001CreateFormEntity> forms) throws ServiceException {
        if (forms.isEmpty())
            return new ArrayList<>();
        loadTwinClasses(forms);
        loadFields(forms);
        List<FaceWT001CreateFormConfig> formConfigs = new ArrayList<>(forms.size());
        for (FaceWT001CreateFormEntity form : forms)
            formConfigs.add(new FaceWT001CreateFormConfig().setConfigEntity(form).setDraftTwin(newDraftTwin(form)));
        faceWT001CreateFormFieldService.loadDraftTwinFields(formConfigs);
        for (FaceWT001CreateFormConfig formConfig : formConfigs)
            for (FaceWT001CreateFormFieldConfig fieldConfig : formConfig.getFields()) {
                FaceWT001CreateFormEntity chainForm = filterVariant(fieldConfig.getConfigEntity().getChainCreateForm());
                if (chainForm != null)
                    fieldConfig.setChainCreateForm(createFormConfigs(List.of(chainForm)).getFirst());
                fieldConfig.setChainFilterForm(faceWT001FilterFormService.getFilterFormConfig(fieldConfig.getConfigEntity().getChainFilterForm()));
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
                .setCreatedAt(Timestamp.from(Instant.now()))
                .setCreatedByUserId(authService.getApiUser().getUserId())
                .setCreatedByUser(authService.getApiUser().getUser())
                .setPermissionSchemaId(authService.getApiUser().getUser().getDetectedPermissionSchemaId());
    }

}
