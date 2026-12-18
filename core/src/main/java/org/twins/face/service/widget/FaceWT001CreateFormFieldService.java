package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGroupedObj;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.featurer.fieldinitializer.FieldInitializer;
import org.twins.core.featurer.fieldtyper.value.FieldValue;
import org.twins.core.holder.EntityRequestCacheHolder;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldEntity;
import org.twins.face.dao.widget.wt001.FaceWT001CreateFormFieldRepository;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001CreateFormFieldService extends FaceMultiVariantsService<FaceWT001CreateFormFieldEntity> {
    private final FaceWT001CreateFormFieldRepository faceWT001CreateFormFieldRepository;
    private final TwinClassFieldService twinClassFieldService;
    private final FaceWT001CreateFormService faceWT001CreateFormService;

    @Override
    public CrudRepository<FaceWT001CreateFormFieldEntity, UUID> entityRepository() {
        return faceWT001CreateFormFieldRepository;
    }

    @Override
    public Function<FaceWT001CreateFormFieldEntity, UUID> entityGetIdFunction() {
        return FaceWT001CreateFormFieldEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001CreateFormFieldEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001CreateFormFieldEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT001CreateFormFieldEntity> getVariants(UUID faceWT001CreateFormId) {
        return faceWT001CreateFormFieldRepository.findByFaceWT001CreateFormId(faceWT001CreateFormId);
    }

    public void loadTwinClassFields(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadTwinClassFields(Collections.singletonList(src));
    }

    public void loadTwinClassFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        twinClassFieldService.load(srcCollection,
                FaceWT001CreateFormFieldEntity::getTwinClassFieldId,
                FaceWT001CreateFormFieldEntity::getTwinClassField,
                FaceWT001CreateFormFieldEntity::setTwinClassField);
    }

    public void loadDraftTwinFields(FaceWT001CreateFormFieldEntity src) throws ServiceException {
        loadDraftTwinFields(Collections.singletonList(src));
    }

    public void loadDraftTwinFields(Collection<FaceWT001CreateFormFieldEntity> srcCollection) throws ServiceException {
        KitGroupedObj<FaceWT001CreateFormFieldEntity, FaceWT001CreateFormEntity, UUID, UUID> pendingFields = new KitGroupedObj<>(
                FaceWT001CreateFormFieldEntity::getId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateFormId,
                FaceWT001CreateFormFieldEntity::getFaceWT001CreateForm,
                FaceWT001CreateFormFieldEntity::setFaceWT001CreateForm
        );
        for (FaceWT001CreateFormFieldEntity field : srcCollection) {
            if (getCreateFormFieldPresetValue(field) != null)
                continue;
            pendingFields.add(field);
        }
        if (pendingFields.isEmpty())
            return;
        //продолж отсюда
        loadTwinClasses(pendingFields);
        loadFields(pendingFields);
        for (FaceWT001CreateFormEntity form : pendingFields) {
            EntityRequestCacheHolder.put(FaceWT001CreateFormEntity.class, DATA_CACHE_PREFIX + form.getId(),
                    newDraftTwin(form));

            List<FaceWT001CreateFormFieldEntity> formFields = faceWT001CreateFormService.filterVariantsSorted(form.getFields());
            form.setFields(new Kit<>(formFields, FaceWT001CreateFormFieldEntity::getId));
            fieldVariants.addAll(formFields);
        }
        faceWT001CreateFormService.loadTwinClassFields(fieldVariants);

        List<TwinEntity> drafts = new ArrayList<>();
        for (int i = 0; i < pendingFields.size(); i++) {
            PendingForm pending = pendingFields.get(i);
            TwinEntity draft = newDraftTwin(pending.form(), pending.headTwin());
            drafts.add(draft);
            pendingFields.set(i, new PendingForm(pending.form(), pending.headTwin(), draft));
        }
        twinService.loadFieldEditability(drafts);

        for (PendingForm pending : pendingFields) {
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
                    new FaceWT001CreateFormService.CreateFormData(headTwin, pending.draftTwin()));
        }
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

    /**
     * Preset value of the create form field, null when the field has none.
     * Serialized to a string by the mapper — the string form of the twin field values.
     */
    public FieldValue getCreateFormFieldPresetValue(FaceWT001CreateFormFieldEntity field) throws ServiceException {
        return faceWT001CreateFormService.getCreateFormTwinDraftSafe(field.getFaceWT001CreateForm()).getFieldValuesKit().get(field.getId());
    }
}
