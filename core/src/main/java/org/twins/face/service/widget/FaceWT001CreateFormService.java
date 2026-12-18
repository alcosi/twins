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
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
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
 * WT001 create forms ({@code face_wt001_create_form} / {@code face_wt001_create_form_field}): the owner of everything
 * concerning the create forms of a WT001 widget — loading the collection into the widget config and resolving the
 * request-dependent form data (head twin, draft twins, presets, editability) for mapping.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormService extends FaceMultiVariantsService<FaceWT001CreateFormEntity> {
    /** Request cache prefix (FaceWT001CreateFormEntity namespace) for the data of a create form resolved for the current request. */
    private static final String DATA_CACHE_PREFIX = "data:";
    /** Request cache prefix (FaceWT001CreateFormFieldEntity namespace) for the preset of a create form field. */
    private static final String FIELD_PRESET_CACHE_PREFIX = "preset:";

    private final FaceWT001CreateFormRepository faceWT001CreateFormRepository;
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final FaceWT001CreateFormFieldService faceWT001CreateFormFieldService;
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
        return faceWT001CreateFormRepository.findByFaceWT001Id(faceWT001Id);
    }

    public void loadCreateForms(FaceWT001Entity src) {
        loadCreateForms(Collections.singletonList(src));
    }

    public void loadCreateForms(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getCreateForms,
                FaceWT001Entity::setCreateForms,
                faceWT001CreateFormRepository::findByFaceWT001IdIn,
                FaceWT001CreateFormEntity::getId,
                FaceWT001CreateFormEntity::getFaceWT001Id,
                FaceWT001CreateFormEntity::setFaceWT001);
    }

    public void loadFields(FaceWT001CreateFormEntity src) {
        loadFields(Collections.singletonList(src));
    }

    public void loadFields(Collection<FaceWT001CreateFormEntity> srcList) {
        loadKit(srcList,
                FaceWT001CreateFormEntity::getId,
                FaceWT001CreateFormEntity::getFields,
                FaceWT001CreateFormEntity::setFields,
                faceWT001CreateFormFieldRepository::findByFaceWT001CreateFormIdIn,
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::setFaceWT001CreateForm);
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

    /**
     * Data of a create form resolved for the current request (depends on the current twin and the current
     * user, so it lives in the request cache — see {@link #resolveCreateFormData(Collection)} — never in
     * entity fields).
     *
     * @param headTwin  twin to send as {@code headTwinId} on create: the twin of the form head pointer; null
     *                  when the form has no pointer (the head is not needed), the pointer resolves to no twin
     *                  or the twin class requires no head
     * @param draftTwin transient twin the presets are evaluated on
     */
    public record CreateFormData(TwinEntity headTwin, TwinEntity draftTwin) {
    }

    /**
     * Preset of a create form field: the initializer result; null when the field has no preset or the
     * initializer failed.
     */
    public record CreateFormFieldPreset(FieldValue value) {
    }

    private record PendingForm(FaceWT001CreateFormEntity form, TwinEntity headTwin, TwinEntity draftTwin) {
    }

    public void resolveCreateFormData(FaceWT001Entity src) throws ServiceException {
        resolveCreateFormData(Collections.singletonList(src));
    }

    /**
     * Prepares the create forms of the widgets for mapping — once per form per request (the result is
     * memoized in the request cache, see {@link #getCreateFormData}):
     * <ol>
     * <li>rule filtering of the form and field variants — the form kit keeps only the valid field variants, sorted;</li>
     * <li>head twin of the form: the twin of the form head pointer, none when the form has no pointer;</li>
     * <li>a draft twin per form (id generated, class with its field kit, head set exactly like the create flow
     * does before its permission checks: {@code TwinService.createTwins} → {@code setHeadSafe} →
     * {@code loadFieldEditability});</li>
     * <li>editability: fields the current user can not edit are dropped from the form together with their
     * preset — the create API would reject them anyway;</li>
     * <li>presets: the form field initializer evaluated on the draft twin. A failed initializer logs an error
     * and leaves the field without a preset — the widget response is not failed.</li>
     * </ol>
     * Must be called after {@link #loadCreateForms(Collection)}.
     */
    public void resolveCreateFormData(Collection<FaceWT001Entity> srcCollection) throws ServiceException {
        List<PendingForm> pendingForms = new ArrayList<>();
        for (FaceWT001Entity src : srcCollection) {
            if (src.getCreateForms() == null)
                continue;
            for (FaceWT001CreateFormEntity form : filterVariants(src.getCreateForms())) {
                if (getCreateFormDataQuietly(form) != null)
                    continue;
                // no pointer => the head is not needed
                TwinEntity headTwin = form.getHeadTwinPointerId() != null
                        ? faceTwinPointerService.getPointer(form.getHeadTwinPointerId()) : null;
                pendingForms.add(new PendingForm(form, headTwin, null));
            }
        }
        if (pendingForms.isEmpty())
            return;

        List<FaceWT001CreateFormEntity> forms = pendingForms.stream().map(PendingForm::form).toList();
        loadTwinClasses(forms);
        loadFields(forms);
        List<FaceWT001CreateFormFieldEntity> fieldVariants = new ArrayList<>();
        for (FaceWT001CreateFormEntity form : forms) {
            List<FaceWT001CreateFormFieldEntity> formFields = faceWT001CreateFormFieldService.filterVariantsSorted(form.getFields());
            form.setFields(new Kit<>(formFields, FaceWT001CreateFormFieldEntity::getId));
            fieldVariants.addAll(formFields);
        }
        faceWT001CreateFormFieldService.loadTwinClassFields(fieldVariants);

        List<TwinEntity> drafts = new ArrayList<>();
        for (int i = 0; i < pendingForms.size(); i++) {
            PendingForm pending = pendingForms.get(i);
            TwinEntity draft = newDraftTwin(pending.form(), pending.headTwin());
            drafts.add(draft);
            pendingForms.set(i, new PendingForm(pending.form(), pending.headTwin(), draft));
        }
        twinService.loadFieldEditability(drafts);

        for (PendingForm pending : pendingForms) {
            FaceWT001CreateFormEntity form = pending.form();
            Map<UUID, Boolean> editability = pending.draftTwin().getTwinFieldEditability();
            List<FaceWT001CreateFormFieldEntity> editableFields = new ArrayList<>();
            for (FaceWT001CreateFormFieldEntity field : form.getFields().getCollection()) {
                if (!Boolean.TRUE.equals(editability.get(field.getTwinClassFieldId())))
                    continue;
                editableFields.add(field);
                FieldValue preset = evaluatePreset(pending.draftTwin(), field);
                EntityRequestCacheHolder.put(FaceWT001CreateFormFieldEntity.class, FIELD_PRESET_CACHE_PREFIX + field.getId(),
                        new CreateFormFieldPreset(preset));
            }
            form.setFields(new Kit<>(editableFields, FaceWT001CreateFormFieldEntity::getId));
            // the head is only meaningful for a class that requires one: for a headless class nothing is sent on create
            TwinEntity headTwin = form.getTwinClass().getHeadTwinClassId() != null ? pending.headTwin() : null;
            EntityRequestCacheHolder.put(FaceWT001CreateFormEntity.class, DATA_CACHE_PREFIX + form.getId(),
                    new CreateFormData(headTwin, pending.draftTwin()));
        }
    }

    /**
     * Transient twin the create form data is evaluated on — the same state a twin has in the create flow
     * right before its edit-permission checks ({@code TwinService.createTwins}: class loaded, head set).
     */
    private TwinEntity newDraftTwin(FaceWT001CreateFormEntity form, TwinEntity headTwin) throws ServiceException {
        TwinClassEntity twinClass = form.getTwinClass();
        TwinEntity draft = new TwinEntity()
                .setId(UuidUtils.generate()) // loadFieldEditability keys its result by twin id
                .setTwinClassId(form.getTwinClassId())
                .setTwinClass(twinClass)
                .setCreateElseUpdate(true);
        if (twinClass.getHeadTwinClassId() != null && headTwin != null) {
            TwinHeadService.setHead(draft, headTwin);
        } else {
            draft.setPermissionSchemaId(authService.getApiUser().getUser().getDetectedPermissionSchemaId());
        }
        return draft;
    }

    /**
     * Preset of the form field: its initializer evaluated on the draft twin. No initializer or an empty result
     * means no preset; a failing initializer (wrong value type, missing param, empty head field, ...) is a
     * configuration error — logged and treated as no preset, the widget response is not failed.
     */
    private FieldValue evaluatePreset(TwinEntity draftTwin, FaceWT001CreateFormFieldEntity field) {
        if (field.getFieldInitializerFeaturerId() == null)
            return null;
        try {
            FieldInitializer<?, ?> initializer = featurerService.getFeaturer(field.getFieldInitializerFeaturerId(), FieldInitializer.class);
            FieldValue value = initializer.tryToInitializeValue(draftTwin, field.getTwinClassField(), field.getFieldInitializerParams());
            return value != null && value.isNotEmpty() ? value : null;
        } catch (Exception e) {
            log.error("create form field preset initialization failed, the field is returned without a preset: {} / twinClassFieldId[{}]",
                    field.logShort(), field.getTwinClassFieldId(), e);
            return null;
        }
    }

    private CreateFormData getCreateFormDataQuietly(FaceWT001CreateFormEntity form) {
        return EntityRequestCacheHolder.get(FaceWT001CreateFormEntity.class, DATA_CACHE_PREFIX + form.getId());
    }

    /**
     * Create form data resolved by {@link #resolveCreateFormData(Collection)} in this request. There is no
     * single-entity fallback here (the draft twins of all forms of the response are checked in one
     * {@code loadFieldEditability} call): the create form mapper prepares the forms in both conversion paths
     * of the WT001 mapper.
     */
    public CreateFormData getCreateFormData(FaceWT001CreateFormEntity form) throws ServiceException {
        CreateFormData data = getCreateFormDataQuietly(form);
        if (data == null)
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION,
                    "create form data is not resolved in this request for " + form.logShort());
        return data;
    }

    /**
     * Twin to send as {@code headTwinId} on create — the twin of the form head pointer; null when the form has
     * no pointer, the pointer resolves to no twin or the form class requires no head.
     */
    public TwinEntity getCreateFormHeadTwin(FaceWT001CreateFormEntity form) throws ServiceException {
        return getCreateFormData(form).headTwin();
    }

    /**
     * Preset value of the create form field, null when the field has none (see {@link #evaluatePreset}).
     * Serialized to a string by the mapper — the string form of the twin field values.
     */
    public FieldValue getCreateFormFieldPresetValue(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        CreateFormFieldPreset preset = EntityRequestCacheHolder.get(FaceWT001CreateFormFieldEntity.class, FIELD_PRESET_CACHE_PREFIX + field.getId());
        if (preset == null)
            throw new ServiceException(ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION,
                    "create form field preset is not resolved in this request for " + field.logShort());
        return preset.value();
    }
}
