package org.cambium.featurer;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.cambium.common.exception.ErrorCodeCommon;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;
import org.cambium.common.util.CollectionUtils;
import org.cambium.common.util.KitUtils;
import org.cambium.common.util.MapUtils;
import org.cambium.featurer.annotations.FeaturerParam;
import org.cambium.featurer.annotations.FeaturerParamType;
import org.cambium.featurer.annotations.FeaturerType;
import org.cambium.featurer.dao.*;
import org.cambium.featurer.exception.ErrorCodeFeaturer;
import org.cambium.featurer.injectors.Injector;
import org.cambium.featurer.params.FeaturerParamEncrypted;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
@Slf4j
@RequiredArgsConstructor
public class FeaturerService {
    final FeaturerRepository featurerRepository;
    final FeaturerTypeRepository featurerTypeRepository;
    final FeaturerParamRepository featurerParamRepository;
    final FeaturerParamTypeRepository featurerParamTypeRepository;
    final FeaturerInjectionRepository injectionRepository;
    List<Featurer> featurerList;
    Hashtable<Integer, Featurer> featurerMap = new Hashtable<>();
    Kit<FeaturerEntity, Integer> featurerEntityKit = new Kit<>(FeaturerEntity::getId);
    Kit<FeaturerTypeEntity, Integer> featurerTypeEntityKit = new Kit<>(FeaturerTypeEntity::getId);
    Hashtable<Integer, Map<String, FeaturerParam>> featurerParamsAnnotationsMap = new Hashtable<>();
    Hashtable<Integer, Map<String, org.cambium.featurer.params.FeaturerParam<?>>> featurerParamsMap = new Hashtable<>();
    Hashtable<Integer, Set<String>> featurerWithEncryptedParamsMap = new Hashtable<>();

    @Value("${twins.dev-mode.enabled:false}")
    private boolean devModeEnabled;

    @Autowired //lazy loading because of circular dependency
    public void setFeaturerList(List<Featurer> featurerList) {
        this.featurerList = featurerList;
    }

    @Autowired
    private ApplicationContext applicationContext;

    @PostConstruct
    public void postConstruct() {
        syncFeaturers();
        // cleaning
        syncedFeaturerTypes = null;
        syncedFeaturerParamTypes = null;
    }

    private void syncFeaturers() {
        log.info("syncFeaturers: started");
        List<FeaturerParamEntity> featurerParamEntityList = new ArrayList<>();
        List<Integer> notForProductionFeaturerIds = new ArrayList<>();
        for (Featurer featurer : featurerList) {
            try {
                // т.к объекты созданы spring, то класс может содержать не все аннотации
                Class<Featurer> featurerClass = (Class<Featurer>) ClassUtils.getUserClass(featurer.getClass());
                org.cambium.featurer.annotations.Featurer featurerAnnotation = featurerClass.getAnnotation(org.cambium.featurer.annotations.Featurer.class);
                FeaturerType featurerTypeAnnotation = featurerClass.getAnnotation(FeaturerType.class);
                if (featurerTypeAnnotation == null) {
                    log.error("FeaturerType is not specified for class[{}]!", featurerClass.getSimpleName());
                    continue;
                }
                syncFeaturerType(featurerTypeAnnotation);
                FeaturerEntity featurerEntity = new FeaturerEntity();
                featurerEntity.setId(featurerAnnotation.id());
                featurerEntity.setName(StringUtils.isNotBlank(featurerAnnotation.name()) ? featurerAnnotation.name() : featurerClass.getSimpleName());
                featurerEntity.setClazz(featurerClass.getName());
                featurerEntity.setFeaturerTypeId(featurerTypeAnnotation.id());
                featurerEntity.setDescription(featurerAnnotation.description());
                Deprecated deprecatedAnnotation = featurerClass.getAnnotation(Deprecated.class);
                if (deprecatedAnnotation != null)
                    featurerEntity.setDeprecated(true);
                featurerEntityKit.add(featurerEntity);
                featurerMap.put(featurerAnnotation.id(), featurer);
                if (featurerAnnotation.notForProduction())
                    notForProductionFeaturerIds.add(featurerAnnotation.id());
                syncFeaturersParams(featurerClass, featurerParamEntityList);
            } catch (Exception e) {
                log.error("Got exception: ", e);
            }
        }
        featurerTypeRepository.saveAll(featurerTypeEntityKit.getCollection());
        featurerRepository.saveAll(featurerEntityKit.getCollection());
        //truncating old params
        featurerParamRepository.deleteAllByFeaturerIdIn(featurerEntityKit.getIdSet());
        featurerParamRepository.saveAll(featurerParamEntityList);
        if (!notForProductionFeaturerIds.isEmpty()) {
            if (devModeEnabled)
                log.warn("syncFeaturers: twins.dev-mode.enabled=true, not-for-production featurers are ACTIVE: {}", notForProductionFeaturerIds);
            else
                log.info("syncFeaturers: not-for-production featurers are blocked (twins.dev-mode.enabled=false): {}", notForProductionFeaturerIds);
        }
        log.info("syncFeaturers: ended");
    }

    private static Set<FeaturerType> syncedFeaturerTypes = new HashSet<>();

    private void syncFeaturerType(FeaturerType featurerTypeAnnotation) {
        if (syncedFeaturerTypes.add(featurerTypeAnnotation)) {
            FeaturerTypeEntity featurerTypeEntity = new FeaturerTypeEntity();
            featurerTypeEntity.setId(featurerTypeAnnotation.id());
            featurerTypeEntity.setName(featurerTypeAnnotation.name());
            featurerTypeEntity.setDescription(featurerTypeAnnotation.description());
            featurerTypeEntityKit.add(featurerTypeEntity);
        }
    }

    private void syncFeaturersParams(Class<Featurer> featurerClass, List<FeaturerParamEntity> featurerParamEntityList) {
        org.cambium.featurer.annotations.Featurer featurerAnnotation = featurerClass.getAnnotation(org.cambium.featurer.annotations.Featurer.class);
        Map<String, org.cambium.featurer.params.FeaturerParam<?>> featurerParamsMap = new HashMap<>();
        Set<String> featurerEncryptedParams = null;
        Map<String, FeaturerParam> featurerParamsAnnotationMap = new HashMap<>();
        for (Field field : featurerClass.getFields()) {
            try {
                FeaturerParam featurerParamAnnotation = field.getAnnotation(FeaturerParam.class);
                if (featurerParamAnnotation != null) {
                    FeaturerParamType featurerParamTypeAnnotation = field.get(null).getClass().getAnnotation(FeaturerParamType.class);
                    if (featurerParamTypeAnnotation == null) {
                        log.error("FeaturerParamType is not specified for param[{}]!", field.getType().getSimpleName());
                        continue;
                    }
                    syncFeaturerParamType(featurerParamTypeAnnotation);
                    FeaturerParamEntity featurerParamEntity = new FeaturerParamEntity();
                    featurerParamEntity.setFeaturerId(featurerAnnotation.id());
                    //для доступа к key, важно чтобы поле было public static final
                    var instance = (org.cambium.featurer.params.FeaturerParam) field.get(null);
                    String key = instance.getKey();
                    featurerParamEntity.setKey(key);
                    featurerParamEntity.setName(featurerParamAnnotation.name());
                    featurerParamEntity.setDescription(featurerParamAnnotation.description());
                    featurerParamEntity.setOrder(featurerParamAnnotation.order());
                    featurerParamEntity.setFeaturerParamTypeId(featurerParamTypeAnnotation.id());
                    featurerParamEntity.setOptional(featurerParamAnnotation.optional());
                    featurerParamEntity.setDefaultValue(!Objects.equals(featurerParamAnnotation.defaultValue(), FeaturerParam.DEFAULT_VALUE_NOT_SET) ? featurerParamAnnotation.defaultValue() : null);
                    featurerParamEntity.setExampleValues(featurerParamAnnotation.exampleValues().length > 0 ? featurerParamAnnotation.exampleValues() : null);
                    featurerParamEntityList.add(featurerParamEntity);
                    featurerParamsMap.put(key, instance);
                    featurerParamsAnnotationMap.put(key, featurerParamAnnotation);
                    if (instance instanceof FeaturerParamEncrypted)
                        featurerEncryptedParams = CollectionUtils.safeAdd(featurerEncryptedParams, key);
                }
            } catch (IllegalAccessException e) {
                log.error("Exception: ", e);
            }
        }
        this.featurerParamsMap.put(featurerAnnotation.id(), featurerParamsMap);
        this.featurerParamsAnnotationsMap.put(featurerAnnotation.id(), featurerParamsAnnotationMap);
        if (CollectionUtils.isNotEmpty(featurerEncryptedParams))
            featurerWithEncryptedParamsMap.put(featurerAnnotation.id(), featurerEncryptedParams);
    }


    private static Set<FeaturerParamType> syncedFeaturerParamTypes = new HashSet<>();

    private void syncFeaturerParamType(FeaturerParamType featurerParamTypeAnnotation) {
        if (syncedFeaturerParamTypes.add(featurerParamTypeAnnotation)) {
            FeaturerParamTypeEntity featurerParamTypeEntity = new FeaturerParamTypeEntity();
            featurerParamTypeEntity.setDescription(featurerParamTypeAnnotation.description());
            featurerParamTypeEntity.setExample(featurerParamTypeAnnotation.example());
            featurerParamTypeEntity.setRegexp(featurerParamTypeAnnotation.regexp());
            featurerParamTypeEntity.setId(featurerParamTypeAnnotation.id());
            featurerParamTypeRepository.save(featurerParamTypeEntity);
        }
    }

    @Deprecated
    public <T extends Featurer> T getFeaturer(FeaturerEntity featurerEntity, Class<T> featurerType) throws ServiceException {
        if (featurerEntity == null)
            throw new ServiceException(ErrorCodeCommon.FEATURER_IS_NULL);
        return getFeaturer(featurerEntity.getId(), featurerType);
    }

    public <T extends Featurer> T getFeaturer(Integer featurerId, Class<T> featurerType) throws ServiceException {
        if (featurerId == null)
            throw new ServiceException(ErrorCodeCommon.FEATURER_IS_NULL);
        Featurer featurer = featurerMap.get(featurerId);
        if (featurer == null)
            throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, "Can not load featurer with id " + featurerId);
        if (!featurerType.isInstance(featurer)) {
            throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, String.format("Featurer %s can not be loaded as %s", featurerId, featurerType.getSimpleName()));
        }
        org.cambium.featurer.annotations.Featurer annotation = ClassUtils.getUserClass(featurer.getClass()).getAnnotation(org.cambium.featurer.annotations.Featurer.class);
        if (annotation.id() != featurerId)
            throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, "Incorrect featurer component id " + featurerId);
        checkAllowedInCurrentMode(annotation);
        return (T) featurer;
    }

    private void checkAllowedInCurrentMode(org.cambium.featurer.annotations.Featurer featurerAnnotation) throws ServiceException {
        if (featurerAnnotation != null && featurerAnnotation.notForProduction() && !devModeEnabled)
            throw new ServiceException(ErrorCodeFeaturer.FEATURER_NOT_FOR_PRODUCTION,
                    "featurer[" + featurerAnnotation.id() + "] " + featurerAnnotation.name() + " is marked as not for production (twins.dev-mode.enabled=false)");
    }

    /**
     * In-memory param definitions of the featurer (synced from annotations at startup), mapped by param key.
     * The runtime class of each FeaturerParam carries the @FeaturerParamType annotation with the param type id.
     */
    public Map<String, org.cambium.featurer.params.FeaturerParam<?>> getFeaturerParams(Integer featurerId) {
        Map<String, org.cambium.featurer.params.FeaturerParam<?>> params = featurerParamsMap.get(featurerId);
        return params != null ? params : Collections.emptyMap();
    }

    /**
     * Returns a copy of the given params with all encrypted-typed params ({@link FeaturerParamEncrypted})
     * removed. Use when params leave the server (REST DTOs and similar): encrypted params hold
     * credentials and must not be exposed, even in their encrypted (stored) form.
     */
    public HashMap<String, String> filterEncryptedParams(Integer featurerId, HashMap<String, String> params) {
        if (params == null || params.isEmpty())
            return params;
        if (featurerId == null) // Hashtable does not accept null keys; no featurer — nothing to filter
            return params;
        Set<String> encryptedParams = featurerWithEncryptedParamsMap.get(featurerId);
        if (CollectionUtils.isEmpty(encryptedParams))
            return params;
        HashMap<String, String> result = new HashMap<>(params);
        result.entrySet().removeIf(entry -> encryptedParams.contains(entry.getKey()));
        return result;
    }

    /**
     * Returns a params map where declared-encrypted params ({@link FeaturerParamEncrypted}) absent
     * from newParams are retained from currentParams. Complements {@link #filterEncryptedParams}:
     * the read path strips encrypted params, so clients cannot echo them back — without this
     * retention a params update would wipe the stored secrets. Returns newParams as-is when the
     * featurer declares no encrypted params; returns a merged copy otherwise.
     */
    public HashMap<String, String> retainAbsentEncryptedParams(Integer featurerId, HashMap<String, String> currentParams, HashMap<String, String> newParams) {
        if (newParams == null)
            return null;
        Set<String> encryptedParams = featurerId != null ? featurerWithEncryptedParamsMap.get(featurerId) : null;
        if (CollectionUtils.isEmpty(encryptedParams))
            return newParams;
        HashMap<String, String> result = new HashMap<>(newParams);
        for (String key : encryptedParams) {
            if (!result.containsKey(key) && currentParams != null) {
                String currentValue = currentParams.get(key);
                if (currentValue != null)
                    result.put(key, currentValue);
            }
        }
        return result;
    }

    @Cacheable("FeaturerEntityListCache")
    public List<FeaturerEntity> getFeaturerEntityList(Class<? extends Featurer> type) {
        FeaturerType featurerTypeAnnotation = type.getAnnotation(FeaturerType.class);
        List<FeaturerEntity> list = featurerRepository.findByFeaturerTypeId(featurerTypeAnnotation.id());
        for (FeaturerEntity featurerEntity : list) {
            featurerEntity.setParams(new Kit<>(featurerParamRepository.findByFeaturer(featurerEntity), FeaturerParamEntity::getKey));
        }
        return list;
    }

    @Cacheable("FeaturerParamEntity")
    public FeaturerParamEntity getFeaturerParamEntity(Integer id, String key) {
        return featurerParamRepository.findByFeaturerIdAndKey(id, key);
    }

    public void loadFeaturerParams(FeaturerEntity featurerEntity) {
        loadFeaturerParams(Collections.singleton(featurerEntity));
    }

    public void loadFeaturerTypes(FeaturerEntity featurerEntity) {
        loadFeaturerTypes(Collections.singleton(featurerEntity));
    }

    public void loadFeaturerTypes(Collection<FeaturerEntity> featurerEntityCollection) {
        for (var featurerEntity : featurerEntityCollection) {
            if (featurerEntity.getFeaturerType() == null) {
                featurerEntity.setFeaturerType(featurerTypeEntityKit.get(featurerEntity.getFeaturerTypeId()));
            }
        }
    }

    public void loadFeaturerParams(Collection<FeaturerEntity> featurerEntityCollection) {
        if (CollectionUtils.isEmpty(featurerEntityCollection))
            return;
        Kit<FeaturerEntity, Integer> needLoad = null;
        for (FeaturerEntity featurerEntity : featurerEntityCollection) {
            if (featurerEntity.getParams() == null) {
                if (needLoad == null) {
                    needLoad = new Kit<>(FeaturerEntity::getId);
                }
                needLoad.add(featurerEntity);
            }
        }
        if (needLoad == null)
            return;
        List<FeaturerParamEntity> allParams = featurerParamRepository.findByFeaturerIdInOrderByOrderAsc(needLoad.getIdSet());
        // EntitySecureFindServiceImpl.loadKit cannot be used because there is not uniq id for params and KitGrouped will throw an exception on key duplicates
        Map<Integer, List<FeaturerParamEntity>> paramsGroupedByFeaturerId = allParams.stream()
                .collect(Collectors.groupingBy(FeaturerParamEntity::getFeaturerId));
        for (FeaturerEntity featurerEntity : needLoad.getCollection()) {
            List<FeaturerParamEntity> params = paramsGroupedByFeaturerId.get(featurerEntity.getId());
            if (params != null)
                featurerEntity.setParams(new Kit<>(params, FeaturerParamEntity::getKey));
            else
                featurerEntity.setParams(Kit.emptyKit());
        }
    }

    public void loadAllFeaturerFieldsParams(Object object) {
        Method[] methods = object.getClass().getMethods();
        for (Method method : methods) {
            if (method.getReturnType().equals(FeaturerEntity.class)) {
                try {
                    FeaturerEntity featurerEntity = (FeaturerEntity) method.invoke(object);
                    if (featurerEntity.getParams() == null)
                        featurerEntity.setParams(new Kit<>(featurerParamRepository.findByFeaturer(featurerEntity), FeaturerParamEntity::getKey));
                } catch (Exception e) {
                    log.error("Exception: ", e);
                }
            }
        }
    }

    public Properties extractProperties(FeaturerEntity featurerEntity, HashMap<String, String> params, Map<String, Object> context) throws ServiceException {
        if (MapUtils.isNotEmpty(context))
            return extractProperties(featurerEntity.getId(), params, context);
        else
            return extractPropertiesCached(featurerEntity.getId(), params);
    }

    public Properties extractProperties(Featurer featurer, HashMap<String, String> params) throws ServiceException {
        return extractPropertiesCached(getFeaturerId(featurer), params);
    }

    public static int getFeaturerId(Featurer featurer) {
        var annotation = featurer.getClass().getAnnotation(org.cambium.featurer.annotations.Featurer.class);
        return annotation.id();
    }

    public Properties extractProperties(Integer featurerId, HashMap<String, String> params, Map<String, Object> context) throws ServiceException {
        Properties ret = new Properties();

        var paramsAnnotationsMap = featurerParamsAnnotationsMap.get(featurerId);

        params = params != null ? params : new HashMap<>();

        int paramsCount = (int) params.values().stream().filter(Objects::nonNull).count();
        int notOptionalParamsCountSetting = (int) paramsAnnotationsMap.values().stream().filter(it -> !it.optional()).count();
        int totalParamsCountSetting = paramsAnnotationsMap.values().size();

        if (paramsCount < notOptionalParamsCountSetting) {
            throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, String.format("Incorrect params count for featurer[%s]. Expected (%s,%s), got %s", featurerId, notOptionalParamsCountSetting, totalParamsCountSetting, paramsCount));
        }

        for (var entry : paramsAnnotationsMap.entrySet()) {
            String value = null;
            if (params.get(entry.getKey()) != null) {
                value = params.get(entry.getKey());
            } else if (!Objects.equals(entry.getValue().defaultValue(), FeaturerParam.DEFAULT_VALUE_NOT_SET)) {
                value = entry.getValue().defaultValue();
            } else if (!entry.getValue().optional()) {
                throw new ServiceException(ErrorCodeFeaturer.INCORRECT_CONFIGURATION, String.format("Incorrect non-optional param[%s] value[null] for featurer[%s].", entry.getKey(), featurerId));
            }
            if (value != null && value.contains("injection@")) {
                try {
                    ret.put(entry.getKey(), extractInjectedProperties(UUID.fromString(StringUtils.substringAfter(value, "@")), context));
                } catch (Exception e) {
                    log.error("error getting value[" + entry.getValue() + "] injected by key[" + entry.getKey() + "]", e);
                    ret.put(entry.getKey(), value);
                }
            } else if (value != null) {
                ret.put(entry.getKey(), value);
            }
        }
        return ret;
    }

    /**
     * @param injectionId - идентификатор инъекции
     * @param context     - необходимые данные для заполнения его значения
     *                    Заполняет properties, значения которых не содержатся напрямую в бд в соответствующем столбце
     *                    ..._params, а подставляются исходя из условий injections_conditions из других таблиц
     * @return значение параметра, которое было получено через инъекцию
     */
    public String extractInjectedProperties(UUID injectionId, Map<String, Object> context) throws Exception {
        FeaturerInjectionEntity injection = injectionRepository.findById(injectionId).orElseThrow(NullPointerException::new);
        return getInjector(injection.getInjectorFeaturer()).doInject(injection, context);
    }

    public Injector getInjector(FeaturerEntity featurerEntity) throws ServiceException {
        return getFeaturer(featurerEntity, Injector.class);
    }

    public FeaturerEntity checkValid(Integer featurerId, HashMap<String, String> featurerParams, Class<? extends Featurer> expectedFeaturerClass) throws ServiceException {
        Featurer featurer = featurerMap.get(featurerId);
        if (featurer == null)
            throw new ServiceException(ErrorCodeCommon.FEATURER_ID_UNKNOWN, "unknown featurer id[" + featurerId + "]");
        if (!expectedFeaturerClass.isInstance(featurer))
            throw new ServiceException(ErrorCodeCommon.FEATURER_INCORRECT_TYPE, "featurer of id[" + featurerId + "] is not of expected type[" + expectedFeaturerClass.getSimpleName() + "]");
        checkAllowedInCurrentMode(ClassUtils.getUserClass(featurer.getClass()).getAnnotation(org.cambium.featurer.annotations.Featurer.class));
        Properties properties = extractProperties(featurer, featurerParams);
        basicParamsValidation(featurerId, properties);
        featurer.extraParamsValidation(properties);
        return featurerRepository.findById(featurerId).get();
    }

    public void basicParamsValidation(Integer featurerId, Properties properties) throws ServiceException {
        var paramsMap = featurerParamsMap.get(featurerId);
        for (var entry : paramsMap.entrySet()) {
            if (properties.getProperty(entry.getKey()) != null) {
                entry.getValue().validate(properties.getProperty(entry.getKey()));
            }
        }
    }

    public FeaturerEntity findEntitySafe(Integer featurerId) throws ServiceException {
        var featurerEntity = featurerEntityKit.get(featurerId);
        if (featurerEntity == null)
            throw new ServiceException(ErrorCodeCommon.FEATURER_ID_UNKNOWN, "unknown featurer id[" + featurerId + "]");
        return featurerEntity;
    }

    public Kit<FeaturerEntity, Integer> findEntitiesSafe(Set<Integer> ids) {
        Kit<FeaturerEntity, Integer> ret = new Kit<>(FeaturerEntity::getId);
        for (var id : ids) {
            ret.add(featurerEntityKit.get(id));
        }
        return ret;
    }

    public <E, K> void loadFeaturers(Collection<E> srcCollection,
                                     Function<? super E, ? extends K> functionGetId,
                                     Function<? super E, Integer> functionGetFeaturerId,
                                     Function<? super E, FeaturerEntity> functionGetFeaturerEntity,
                                     BiConsumer<E, FeaturerEntity> functionSetFeaturerEntity) {
        if (srcCollection.isEmpty()) {
            return;
        }
        KitGrouped<E, K, Integer> needLoad = KitUtils.createNeedLoadGrouped(srcCollection, functionGetId, functionGetFeaturerId, functionGetFeaturerEntity);
        if (KitUtils.isEmpty(needLoad)) {
            return;
        }
        Kit<FeaturerEntity, Integer> featurers = findEntitiesSafe(needLoad.getGroupedKeySet());
        int featurerId = 0;
        for (var item : needLoad) {
            featurerId = functionGetFeaturerId.apply(item);
            functionSetFeaturerEntity.accept(item, featurers.get(featurerId));
        }
    }

    public HashMap<String, String> prepareForStore(Integer featurerId, HashMap<String, String> featurerParams) throws ServiceException {
        if (null == featurerId) return null;
        Featurer featurer = featurerMap.get(featurerId);
        if (featurer == null)
            throw new ServiceException(ErrorCodeCommon.FEATURER_ID_UNKNOWN, "unknown featurer id[" + featurerId + "]");
        var paramsMap = featurerParamsMap.get(featurerId);
        for (var entry : paramsMap.entrySet()) {
            var key = entry.getKey();
            var value = featurerParams.get(key);
            var preparedForStoreValue = entry.getValue().prepareForStore(value);
            if (!Objects.equals(value, preparedForStoreValue)) {
                featurerParams.put(key, preparedForStoreValue);
            }
        }
        return featurerParams;
    }

    @Cacheable(value = "FeaturerExtractPropertiesCache", key = "T(org.cambium.featurer.FeaturerService).toConfigKey(#featurerId, #params)")
    public Properties extractProperties(Integer featurerId, HashMap<String, String> params) throws ServiceException {
        return extractProperties(featurerId, params, Collections.emptyMap());
    }

    private Properties extractPropertiesCached(Integer featurerId, HashMap<String, String> params) throws ServiceException {
        return applicationContext.getBean(FeaturerService.class).extractProperties(featurerId, params); //self proxy
    }

    public static String toConfigKey(int featurerId, HashMap<String, String> params) {
        return DigestUtils.sha256Hex(featurerId + "|" + MapUtils.canonical(params));
    }

    public static String toConfigKey(Featurer featurer, HashMap<String, String> params) {
        return toConfigKey(getFeaturerId(featurer), params);
    }
}
