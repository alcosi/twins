package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.twinclassfield.TwinClassFieldService;
import org.twins.face.dao.widget.wt001.*;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormConfig;
import org.twins.face.domain.widget.wt001.FaceWT001FilterFormFieldConfig;

import java.util.*;
import java.util.function.Function;

/**
 * WT001 filter forms ({@code face_wt001_filter_form}): loading every form of a widget in one query
 * (top-level and chain forms alike), the fields kit of a form, the chain form binding of a field and the
 * filter form configs resolved for the request ({@link #getFilterFormConfigs} — the model the filter form
 * mapper converts: the form row with its field rows valid for the twin). The field rows themselves belong to
 * {@link FaceWT001FilterService}.
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001FilterFormService extends FaceMultiVariantsService<FaceWT001FilterFormEntity> {
    private final FaceWT001FilterFormRepository faceWT001FilterFormRepository;
    private final FaceWT001FilterRepository faceWT001FilterRepository;
    private final FaceWT001FilterService faceWT001FilterService;
    private final TwinClassFieldService twinClassFieldService;

    @Override
    public CrudRepository<FaceWT001FilterFormEntity, UUID> entityRepository() {
        return faceWT001FilterFormRepository;
    }

    @Override
    public Function<FaceWT001FilterFormEntity, UUID> entityGetIdFunction() {
        return FaceWT001FilterFormEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT001FilterFormEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(FaceWT001FilterFormEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        if (entityValidateMode != EntitySmartService.EntityValidateMode.beforeSave
                || entity.getChainFaceWT001FilterFormFieldId() == null)
            return true;
        FaceWT001FilterFormFieldEntity chainField = faceWT001FilterRepository.findById(entity.getChainFaceWT001FilterFormFieldId()).orElse(null);
        if (chainField == null)
            return logErrorAndReturnFalse(entity.logNormal() + " chain field " + entity.getChainFaceWT001FilterFormFieldId() + " does not exist");
        FaceWT001FilterFormEntity ownerForm = faceWT001FilterFormRepository.findById(chainField.getFaceWT001FilterFormId()).orElse(null);
        if (ownerForm == null || entity.getFaceWT001Id() == null || !entity.getFaceWT001Id().equals(ownerForm.getFaceWT001Id()))
            return logErrorAndReturnFalse(entity.logNormal() + " chain field belongs to another widget");
        twinClassFieldService.load(Collections.singletonList(chainField),
                FaceWT001FilterFormFieldEntity::getTwinClassFieldId,
                FaceWT001FilterFormFieldEntity::getTwinClassField,
                FaceWT001FilterFormFieldEntity::setTwinClassField);
        if (twinClassFieldService.getConfiguredLink(chainField.getTwinClassField()) == null)
            return logErrorAndReturnFalse(entity.logNormal() + " chain field twinClassField[" + chainField.getTwinClassFieldId() + "] does not point to a twin via a link");
        return true;
    }

    @Override
    public List<FaceWT001FilterFormEntity> getVariants(UUID faceWT001Id) {
        return faceWT001FilterFormRepository.findByFaceWT001IdAndActiveTrue(faceWT001Id);
    }

    public void loadFilterForms(FaceWT001Entity src) {
        loadFilterForms(Collections.singletonList(src));
    }

    /**
     * Loads ALL filter forms of the widgets in one query and builds the {@code rootFilterForms}
     * rendering view. Chain forms are linked onto the fields when the fields load.
     */
    public void loadFilterForms(Collection<FaceWT001Entity> srcList) {
        loadKit(srcList,
                FaceWT001Entity::getId,
                FaceWT001Entity::getFilterForms,
                FaceWT001Entity::setFilterForms,
                faceWT001FilterFormRepository::findByFaceWT001IdInAndActiveTrue,
                FaceWT001FilterFormEntity::getId,
                FaceWT001FilterFormEntity::getFaceWT001Id,
                FaceWT001FilterFormEntity::setFaceWT001);
        collectRootFilterForms(srcList);
    }

    /**
     * Puts the chain roots into {@code rootFilterForms}. Idempotent: widgets with an already built
     * view or a not-yet-loaded kit are skipped.
     */
    public void collectRootFilterForms(Collection<FaceWT001Entity> srcList) {
        for (FaceWT001Entity widget : srcList) {
            if (widget.getRootFilterForms() != null || widget.getFilterForms() == null)
                continue;
            List<FaceWT001FilterFormEntity> rootForms = new ArrayList<>();
            for (FaceWT001FilterFormEntity form : widget.getFilterForms().getCollection())
                if (form.getChainFaceWT001FilterFormFieldId() == null)
                    rootForms.add(form);
            widget.setRootFilterForms(new Kit<>(rootForms, FaceWT001FilterFormEntity::getId));
        }
    }

    public void loadFields(FaceWT001FilterFormEntity src) {
        loadFields(Collections.singletonList(src));
    }

    /**
     * Loads the fields kits of the forms and links the chain filter form of every just-loaded field.
     */
    public void loadFields(Collection<FaceWT001FilterFormEntity> srcList) {
        loadKit(srcList,
                FaceWT001FilterFormEntity::getId,
                FaceWT001FilterFormEntity::getFields,
                FaceWT001FilterFormEntity::setFields,
                faceWT001FilterRepository::findByFaceWT001FilterFormIdInAndActiveTrue,
                FaceWT001FilterFormFieldEntity::getId,
                FaceWT001FilterFormFieldEntity::getFaceWT001FilterFormId,
                FaceWT001FilterFormFieldEntity::setFaceWT001FilterForm);
        collectChainFilterForms(srcList);
    }

    /**
     * Links chain filter forms onto the fields of the given forms. Structural only: the twin context is
     * checked by {@link #getFilterFormConfigs}. Idempotent. The chain graph is loop-free (DB trigger).
     */
    public void collectChainFilterForms(Collection<FaceWT001FilterFormEntity> srcList) {
        for (FaceWT001FilterFormEntity form : srcList) {
            if (form.getChainFormByFieldId() != null || form.getFields() == null)
                continue;
            Map<UUID, FaceWT001FilterFormEntity> ownChainForms = new HashMap<>();
            if (form.getFaceWT001() != null && form.getFaceWT001().getFilterForms() != null) {
                Set<UUID> fieldIds = new HashSet<>();
                for (FaceWT001FilterFormFieldEntity field : form.getFields().getCollection())
                    fieldIds.add(field.getId());
                for (FaceWT001FilterFormEntity siblingForm : form.getFaceWT001().getFilterForms().getCollection()) {
                    UUID chainFieldId = siblingForm.getChainFaceWT001FilterFormFieldId();
                    if (chainFieldId != null && fieldIds.contains(chainFieldId))
                        ownChainForms.put(chainFieldId, siblingForm);
                }
            }
            form.setChainFormByFieldId(ownChainForms);
            for (FaceWT001FilterFormFieldEntity field : form.getFields().getCollection())
                field.setChainFilterForm(ownChainForms.get(field.getId()));
        }
    }

    /**
     * Resolves the filter forms of the widget for the current request context — the model the filter form
     * mapper converts. The chain roots valid for the twin, sorted by order (the {@code rootFilterForms} view of
     * {@link #loadFilterForms}); the chain filter form of a rendered field is resolved the same way and nested
     * into the field config.
     */
    public List<FaceWT001FilterFormConfig> getFilterFormConfigs(FaceWT001Entity widget) throws ServiceException {
        loadFilterForms(widget);
        return filterFormConfigs(filterVariantsSorted(widget.getRootFilterForms()));
    }

    /**
     * Resolves the given forms, all of them in one batch: the fields kit of every form, then the field rows
     * valid for the twin of each, then the chain filter form of every rendered field row — a structural link
     * on the cacheable field row, the twin context is checked here. The chain roots of a widget arrive
     * together; a chain filter form arrives on its own, from the field row it is bound to. The chain graph is
     * loop-free (DB trigger), so the recursion needs no depth guard.
     */
    private List<FaceWT001FilterFormConfig> filterFormConfigs(List<FaceWT001FilterFormEntity> forms) throws ServiceException {
        if (forms.isEmpty())
            return new ArrayList<>();
        loadFields(forms);
        List<FaceWT001FilterFormConfig> formConfigs = new ArrayList<>(forms.size());
        for (FaceWT001FilterFormEntity form : forms) {
            List<FaceWT001FilterFormFieldConfig> fieldConfigs = new ArrayList<>();
            for (FaceWT001FilterFormFieldEntity field : faceWT001FilterService.filterVariantsSorted(form.getFields()))
                fieldConfigs.add(new FaceWT001FilterFormFieldConfig().setConfig(field));
            formConfigs.add(new FaceWT001FilterFormConfig().setConfig(form).setFields(fieldConfigs));
        }
        for (FaceWT001FilterFormConfig formConfig : formConfigs)
            for (FaceWT001FilterFormFieldConfig fieldConfig : formConfig.getFields()) {
                FaceWT001FilterFormEntity chainForm = filterVariant(fieldConfig.getConfig().getChainFilterForm());
                if (chainForm != null)
                    fieldConfig.setChainFilterForm(filterFormConfigs(List.of(chainForm)).getFirst());
            }
        return formConfigs;
    }
}
