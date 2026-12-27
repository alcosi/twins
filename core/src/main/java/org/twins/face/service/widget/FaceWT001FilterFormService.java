package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.KitUtils;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.service.face.FaceMultiVariantsService;
import org.twins.core.service.face.FaceSearchContextService;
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
 * {@link FaceWT001FilterService}. A filter form bound to a create form field is resolved here as well
 * ({@link #getFilterFormConfig}).
 */
@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT001FilterFormService extends FaceMultiVariantsService<FaceWT001FilterFormEntity> {
    private final FaceWT001FilterFormRepository faceWT001FilterFormRepository;
    private final FaceWT001FilterRepository faceWT001FilterRepository;
    private final FaceWT001FilterService faceWT001FilterService;
    private final FaceSearchContextService faceSearchContextService;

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
     * Puts the roots into {@code rootFilterForms} ({@code root} is true) — the rendering view of the filter
     * forms: the top-level list of the widget. A root can be the chain filter form of a field at the same time
     * ({@link #collectChainFilterForms}) — the form then arrives both ways. Idempotent: widgets with an already
     * built view or a not-yet-loaded kit are skipped.
     */
    public void collectRootFilterForms(Collection<FaceWT001Entity> srcList) {
        for (FaceWT001Entity widget : srcList) {
            if (widget.getRootFilterForms() != null || widget.getFilterForms() == null)
                continue;
            List<FaceWT001FilterFormEntity> rootForms = new ArrayList<>();
            for (FaceWT001FilterFormEntity form : widget.getFilterForms().getCollection())
                if (Boolean.TRUE.equals(form.getRoot()))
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
     * Links the chain filter form of the fields of the given forms onto them ({@code chain_face_wt001_filter_form_id}
     * of {@code face_wt001_filter_form_field} — the panel narrowing the dropdown of the field). The bound form is
     * a filter form of the same widget (a DB rule), so it is taken from the filter forms kit of the widget, reached
     * through the form's {@code faceWT001} back-pointer (the widget kit invariant of
     * {@link #loadFilterForms(Collection)}). One form can be the chain form of several fields and a root at the
     * same time. STRICTLY STRUCTURAL: no variant filtering here, the entities can be cached and must carry no
     * request-dependent data — the twin-context check runs when the filter form configs are assembled
     * ({@link #filterFormConfigs}). A bound form that is not among the active filter forms of the widget leaves
     * the field without a chain form, like an unbound one. The chain graph is loop-free (DB trigger, migration
     * V1.4.418.01), so the nested chain forms are resolved recursively without a depth guard. Idempotent: the
     * links are structural and survive on the cached entity — a field that is already linked, or that has no
     * form bound, is not touched again.
     */
    public void collectChainFilterForms(Collection<FaceWT001FilterFormEntity> srcList) {
        for (FaceWT001FilterFormEntity form : srcList) {
            if (form.getFields() == null)
                continue;
            for (FaceWT001FilterFormFieldEntity field : form.getFields().getCollection()) {
                if (field.getChainFilterForm() != null || field.getChainFaceWT001FilterFormId() == null)
                    continue;
                field.setChainFilterForm(KitUtils.getOrNull(form.getFaceWT001(), FaceWT001Entity::getFilterForms, field.getChainFaceWT001FilterFormId()));
            }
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
     * Resolves one filter form for the current request context — a form bound outside the filter forms of
     * the widget: the chain filter form of a WT001 create form field
     * ({@code FaceWT001CreateFormService.createFormConfigs}). The field rows valid for the twin, sorted by
     * order, each with the chain filter form of its own. Null when the form is null or its variant rule is
     * not valid for the twin.
     */
    public FaceWT001FilterFormConfig getFilterFormConfig(FaceWT001FilterFormEntity form) throws ServiceException {
        FaceWT001FilterFormEntity validForm = filterVariant(form);
        return validForm == null ? null : filterFormConfigs(List.of(validForm)).getFirst();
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
        Map<UUID, Map<String, String>> searchParamsByContextId = collectSearchParams(forms);
        List<FaceWT001FilterFormConfig> formConfigs = new ArrayList<>(forms.size());
        for (FaceWT001FilterFormEntity form : forms) {
            List<FaceWT001FilterFormFieldConfig> fieldConfigs = new ArrayList<>();
            for (FaceWT001FilterFormFieldEntity field : faceWT001FilterService.filterVariantsSorted(form.getFields()))
                fieldConfigs.add(new FaceWT001FilterFormFieldConfig()
                        .setConfigEntity(field)
                        .setSearchParams(field.getSearchContextId() == null ? Map.of() : searchParamsByContextId.getOrDefault(field.getSearchContextId(), Map.of())));
            formConfigs.add(new FaceWT001FilterFormConfig().setConfigEntity(form).setFields(fieldConfigs));
        }
        for (FaceWT001FilterFormConfig formConfig : formConfigs)
            for (FaceWT001FilterFormFieldConfig fieldConfig : formConfig.getFields()) {
                FaceWT001FilterFormEntity chainForm = filterVariant(fieldConfig.getConfigEntity().getChainFilterForm());
                if (chainForm != null)
                    fieldConfig.setChainFilterForm(filterFormConfigs(List.of(chainForm)).getFirst());
            }
        return formConfigs;
    }

    /**
     * The params of the dropdown search contexts of the fields of the given forms — one collection call for
     * the whole list ({@code FaceSearchContextService.collect}); a field without a context takes the empty
     * params.
     */
    private Map<UUID, Map<String, String>> collectSearchParams(List<FaceWT001FilterFormEntity> forms) throws ServiceException {
        Set<UUID> contextIds = new HashSet<>();
        for (FaceWT001FilterFormEntity form : forms)
            for (FaceWT001FilterFormFieldEntity field : form.getFields().getCollection())
                if (field.getSearchContextId() != null)
                    contextIds.add(field.getSearchContextId());
        return faceSearchContextService.collect(contextIds);
    }
}
