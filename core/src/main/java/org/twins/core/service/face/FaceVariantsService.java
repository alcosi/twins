package org.twins.core.service.face;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.twins.core.dao.face.FaceEntity;
import org.twins.core.dao.face.FaceVariantEntity;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.service.twinpointer.TwinPointerValidatorRuleService;

import java.util.*;

@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
public abstract class FaceVariantsService<T extends FaceVariantEntity> extends EntitySecureFindServiceImpl<T> {
    @Autowired
    private FaceTwinPointerValidatorRuleService faceTwinPointerValidatorRuleService;

    @Autowired
    private FaceService faceService;

    @Autowired
    private TwinPointerValidatorRuleService twinPointerValidatorRuleService;

    /**
     * Resolves the single variant applicable to the current twin context. Keyed by the face id -
     * use it for configs hanging directly off the face (face_nb001, face_pg001, ...): the face is
     * looked up (and read-checked) first. Absence is a misconfiguration: throws
     * FACE_NO_CONFIG_IS_SUITABLE when nothing applies and FACE_CONFIG_IS_NOT_UNIQ on ambiguity.
     */
    public T findSingleVariant(UUID faceId) throws ServiceException {
        FaceEntity face = faceService.findEntitySafe(faceId);
        T variant = findSingleVariantOrNull(faceId);
        if (variant == null) {
            throw new ServiceException(ErrorCodeTwins.FACE_NO_CONFIG_IS_SUITABLE, "not suitable config variant was found for " + face.logNormal());
        }
        return variant;
    }

    /**
     * Null-tolerant counterpart of {@link #findSingleVariant(UUID)}: same resolution, but absence
     * is a normal state (a navbar without breadcrumbs) and returns null instead of throwing
     * FACE_NO_CONFIG_IS_SUITABLE. Keyed by whatever {@link #getVariants(UUID)} means for this
     * service - for configs hanging directly off the face that is the face id, for nested configs
     * (menu items, breadcrumbs) the parent config variant id (face_nb001.id), so no face lookup
     * happens here. Ambiguity still fails with FACE_CONFIG_IS_NOT_UNIQ. Validator rules are
     * twin-relative: without a twin context, rule-based variants are treated as unsuitable
     * (fail-closed), so only rule-less variants can resolve.
     */
    public T findSingleVariantOrNull(UUID ownerKey) throws ServiceException {
        List<T> suitable = filterVariants(ownerKey);
        if (suitable.size() > 1) {
            throw new ServiceException(ErrorCodeTwins.FACE_CONFIG_IS_NOT_UNIQ, "too many suitable config variants were found for key[" + ownerKey + "]");
        }
        return suitable.isEmpty() ? null : suitable.getFirst();
    }

    /**
     * Same resolution as {@link #findSingleVariantOrNull(UUID)}, but over a pre-loaded variant
     * set (bulk-loaded for collections in beforeCollectionConversion to avoid per-item queries).
     */
    public T findSingleVariantOrNull(Collection<T> variants) throws ServiceException {
        List<T> suitable = filterVariants(variants);
        if (suitable.size() > 1) {
            throw new ServiceException(ErrorCodeTwins.FACE_CONFIG_IS_NOT_UNIQ, "too many suitable config variants were found");
        }
        return suitable.isEmpty() ? null : suitable.getFirst();
    }

    public T findSingleVariant(UUID faceId, UUID currentTwinId) throws ServiceException {
        faceService.getRequestFacePointers().setCurrentTwinId(currentTwinId);
        return findSingleVariant(faceId);
    }

    public List<T> filterVariants(UUID faceId) throws ServiceException {
        return filterVariants(getVariants(faceId));
    }

    public List<T> filterVariants(Kit<T, UUID> variants) throws ServiceException {
        return filterVariants(variants.getCollection());
    }

    public List<T> filterVariants(Collection<T> variants) throws ServiceException {
        List<T> filteredVariants = new ArrayList<>();
        for (T variant : variants) {
            if (variant.getTwinPointerValidatorRuleId() == null ||
                    faceTwinPointerValidatorRuleService.isValid(variant.getTwinPointerValidatorRuleId())) {
                filteredVariants.add(variant);
            }
        }
        return filteredVariants;
    }

    /**
     * Single-entity counterpart of {@link #filterVariants(Collection)}: returns the variant itself
     * when its twin pointer validator rule passes (or is not configured), null when the variant is
     * hidden by its rule. Null input maps to null.
     */
    public T filterVariant(T variant) throws ServiceException {
        if (variant == null)
            return null;
        List<T> filtered = filterVariants(Collections.singletonList(variant));
        return filtered.isEmpty() ? null : filtered.getFirst();
    }

    public List<T> filterVariants(UUID faceId, UUID currentTwinId) throws ServiceException {
        faceService.getRequestFacePointers().setCurrentTwinId(currentTwinId);
        return filterVariants(faceId);
    }

    public abstract List<T> getVariants(UUID of);

    public void loadTwinPointerValidatorRules(T src) throws ServiceException {
        loadTwinPointerValidatorRules(Collections.singletonList(src));
    }

    /**
     * Bulk-loads the transient twinPointerValidatorRule of each variant (shipped as a related object
     * in MANAGED face mode).
     */
    public void loadTwinPointerValidatorRules(Collection<T> srcCollection) throws ServiceException {
        twinPointerValidatorRuleService.load(srcCollection,
                FaceVariantEntity::getTwinPointerValidatorRuleId,
                FaceVariantEntity::getTwinPointerValidatorRule,
                FaceVariantEntity::setTwinPointerValidatorRule);
    }

    /**
     * Resolves the face for read-denial checks without its own read check: the denial verdict
     * is the return value of {@code isEntityReadDenied}, not an exception.
     */
    protected FaceEntity findFaceForReadCheck(UUID faceId) throws ServiceException {
        return faceService.findEntity(faceId,
                EntitySmartService.FindMode.ifEmptyThrows,
                EntitySmartService.ReadPermissionCheckMode.none,
                EntitySmartService.EntityValidateMode.none);
    }
}
