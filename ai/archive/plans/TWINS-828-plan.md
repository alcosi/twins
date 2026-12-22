# Рефакторинг: унификация работы с `prepareForStore` в update-методах

**Дата:** 2026-05-20 (обновлено после удаления @Transient полей)
**Тема:** Устранение дублирования кода при обновлении featurer-полей сущностей

---

## 1. Текущее состояние

После удаления `@Transient FeaturerEntity` полей и `setXxxFeaturer(entity)` вызовов, все update-методы приведены к единому паттерну. Дублирование сохраняется — **12 update-методов** и **4 create/validate-фрагмента** содержат идентичный код.

### Единый паттерн update-метода

```java
public void updateXxxFeaturer(Entity dbEntity, Integer newFeaturerId,
        HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
    // [опционально] Null/0 guard — если featurerId не передан, но params переданы
    if (newFeaturerId == null || newFeaturerId == 0) {
        if (MapUtils.isEmpty(newFeaturerParams))
            return;
        else
            newFeaturerId = dbEntity.getXxxFeaturerId();
    }
    // Проверка изменения featurerId + валидация
    if (changesHelper.isChanged("xxxFeaturerId", dbEntity.getXxxFeaturerId(), newFeaturerId)) {
        featurerService.checkValid(newFeaturerId, newFeaturerParams, XxxClass.class);
        dbEntity.setXxxFeaturerId(newFeaturerId);  // <-- newFeaturerId напрямую
    }
    // Подготовка params
    featurerService.prepareForStore(newFeaturerId, newFeaturerParams);
    // Проверка изменения params
    if (!MapUtils.areEqual(dbEntity.getXxxParams(), newFeaturerParams)) {
        changesHelper.add("xxxParams", dbEntity.getXxxParams(), newFeaturerParams);
        dbEntity.setXxxParams(newFeaturerParams);
    }
}
```

### Единый паттерн create/validate

```java
featurerService.checkValid(entity.getXxxFeaturerId(), entity.getXxxParams(), XxxClass.class);
featurerService.prepareForStore(entity.getXxxFeaturerId(), entity.getXxxParams());
```

---

## 2. Каталог всех использований

### Update-методы (с ChangesHelper)

| # | Сервис | Метод | featurerId поле | params поле | Featurer класс | Null/0 guard |
|---|--------|-------|-----------------|-------------|----------------|-------------|
| 1 | DomainService | `updateBusinessAccountInitiatorFeaturerId` | `businessAccountInitiatorFeaturerId` | `businessAccountInitiatorParams` | `BusinessAccountInitiator` | Да |
| 2 | DomainService | `updateUserGroupManagerFeaturerId` | `userGroupManagerFeaturerId` | `userGroupManagerParams` | `UserGroupManager` | Да |
| 3 | TwinClassService | `updateHeadHunterFeaturer` | `headHunterFeaturerId` | `headHunterParams` | `HeadHunter` | Нет |
| 4 | TwinClassFieldService | `updateTwinClassField_FieldTyperFeaturerId` | `fieldTyperFeaturerId` | `fieldTyperParams` | `FieldTyper` | Да |
| 5 | TwinClassFieldService | `updateTwinClassField_TwinSorterFeaturerId` | `twinSorterFeaturerId` | `twinSorterParams` | `TwinSorter` | Да |
| 6 | TwinClassFieldService | `updateTwinClassField_FieldInitializerFeaturerId` | `fieldInitializerFeaturerId` | `fieldInitializerParams` | `FieldInitializer` | Да |
| 7 | TwinClassFieldConditionService | `updateConditionEvaluatorFeaturer` | `conditionEvaluatorFeaturerId` | `conditionEvaluatorParams` | `Multiplier` | Да |
| 8 | TwinTriggerService | `updateTwinTriggerFeaturer` | `twinTriggerFeaturerId` | `twinTriggerParam` | `TwinTrigger` | Да |
| 9 | LinkService | `updateLinkerFeaturer` | `linkerFeaturerId` | `linkerParams` | `Linker` | Нет |
| 10 | FactoryPipelineStepService | `updateFillerFeaturerId` | `fillerFeaturerId` | `fillerParams` | `Filler` | Да |
| 11 | FactoryMultiplierService | `updateMultiplierFeaturerId` | `multiplierFeaturerId` | `multiplierParams` | `Multiplier` | Да |
| 12 | ProjectionService | `updateFieldProjectorFeaturerId` | `fieldProjectorFeaturerId` | `fieldProjectorParams` | `FieldTyper` | Да |
| 13 | HistoryNotificationRecipientCollectorService | `updateRecipientResolverFeaturer` | `recipientResolverFeaturerId` | `recipientResolverParams` | `RecipientResolver` | Да |

### Create/Validate-фрагменты (без ChangesHelper)

| # | Сервис | Контекст | Featurer класс |
|---|--------|----------|----------------|
| 14 | TwinClassService | `saveTwinClass` — HeadHunter | `HeadHunter` |
| 15 | TwinTriggerService | `saveTrigger` | `TwinTrigger` |
| 16 | HistoryNotificationRecipientCollectorService | `saveRecipientCollectors` | `RecipientResolver` |
| 17 | TwinClassFieldService | `validate` — FieldTyper | `FieldTyper` |
| 18 | FactoryPipelineStepService | `validate` — Filler | `Filler` |
| 19 | FactoryMultiplierService | `validate` — Multiplier | `Multiplier` |

---

## 3. Найденные и исправленные баги

Все баги — последствия copy-paste при написании идентичных блоков. Исправлены:

| # | Файл | Описание |
|---|------|----------|
| 1 | FactoryPipelineStepService | `TwinFactoryMultiplierEntity.Fields.multiplierFeaturerId` → `TwinFactoryPipelineStepEntity.Fields.fillerFeaturerId` в `changesHelper.isChanged` |
| 2 | FactoryPipelineStepService | `TwinFactoryMultiplierEntity.Fields.multiplierParams` → `TwinFactoryPipelineStepEntity.Fields.fillerParams` в `changesHelper.add` |
| 3 | TwinClassFieldService | `getFieldTyperFeaturerId()` → `getTwinSorterFeaturerId()` — сравнивалось неправильное поле |
| 4 | TwinTriggerService | `newFeaturerParams.isEmpty()` → `MapUtils.isEmpty()` + `.equals()` → `MapUtils.areEqual()` — NPE при null params |
| 5 | TwinClassFieldConditionService | `TwinFactoryMultiplierEntity.Fields.multiplierFeaturerId` → `TwinClassFieldConditionEntity.Fields.conditionEvaluatorFeaturerId` |
| 6 | HistoryNotificationRecipientCollectorService | `TwinClassFieldEntity.Fields.fieldTyperParams` → `HistoryNotificationRecipientCollectorEntity.Fields.recipientResolverParams` |
| 7 | TwinClassService | `prepareForStore(dbEntity.getHeadHunterFeaturerId(), ...)` → `prepareForStore(newHeadhunterFeaturerId, ...)` — использовался старый ID |

---

## 4. Предложение: два метода в `EntitySecureFindServiceImpl`

### 4.1. `updateEntityFeaturerField` — для update-методов

```java
protected <T> void updateEntityFeaturerField(
        T dbEntity,
        Integer newFeaturerId,
        HashMap<String, String> newFeaturerParams,
        Function<T, Integer> getFeaturerId,
        BiConsumer<T, Integer> setFeaturerId,
        Function<T, HashMap<String, String>> getParams,
        BiConsumer<T, HashMap<String, String>> setParams,
        String featurerIdField,
        String paramsField,
        Class<? extends Featurer> expectedClass,
        ChangesHelper changesHelper) throws ServiceException {

    Integer currentFeaturerId = getFeaturerId.apply(dbEntity);
    HashMap<String, String> currentParams = getParams.apply(dbEntity);

    // Null/0 guard: если featurerId не задан — проверяем, есть ли params
    if (newFeaturerId == null || newFeaturerId == 0) {
        if (MapUtils.isEmpty(newFeaturerParams))
            return;
        newFeaturerId = currentFeaturerId;
    }

    // Проверка изменения featurerId
    if (changesHelper.isChanged(featurerIdField, currentFeaturerId, newFeaturerId)) {
        featurerService.checkValid(newFeaturerId, newFeaturerParams, expectedClass);
        setFeaturerId.accept(dbEntity, newFeaturerId);
    }

    // Подготовка params к хранению
    featurerService.prepareForStore(newFeaturerId, newFeaturerParams);

    // Проверка изменения params
    if (!MapUtils.areEqual(currentParams, newFeaturerParams)) {
        changesHelper.add(paramsField, currentParams, newFeaturerParams);
        setParams.accept(dbEntity, newFeaturerParams);
    }
}
```

**Ключевые упрощения относительно первоначального предложения:**
- Нет перегрузки с `setFeaturerEntity` — @Transient поля удалены
- `checkValid` вызывается void (результат не используется) — `newFeaturerId` передаётся напрямую в `setFeaturerId.accept()`
- `currentFeaturerId` и `currentParams` читаются один раз в начале — избегаем повторных вызовов getter'ов

### 4.2. `validateAndPrepareFeaturer` — для create/validate

```java
protected void validateAndPrepareFeaturer(
        Integer featurerId,
        HashMap<String, String> featurerParams,
        Class<? extends Featurer> expectedClass) throws ServiceException {
    featurerService.checkValid(featurerId, featurerParams, expectedClass);
    featurerService.prepareForStore(featurerId, featurerParams);
}
```

---

## 5. Примеры использования (ДО → ПОСЛЕ)

### Пример 1: DomainService.updateBusinessAccountInitiatorFeaturerId

**До** (14 строк):
```java
public void updateBusinessAccountInitiatorFeaturerId(DomainEntity dbDomainEntity, Integer newFeaturerId,
        HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
    if (newFeaturerId == null || newFeaturerId == 0) {
        if (MapUtils.isEmpty(newFeaturerParams))
            return;
        else
            newFeaturerId = dbDomainEntity.getBusinessAccountInitiatorFeaturerId();
    }
    if (changesHelper.isChanged(DomainEntity.Fields.businessAccountInitiatorFeaturerId,
            dbDomainEntity.getBusinessAccountInitiatorFeaturerId(), newFeaturerId)) {
        FeaturerEntity newBusinessAccountInitiatorFeaturer = featurerService.checkValid(
                newFeaturerId, newFeaturerParams, BusinessAccountInitiator.class);
        dbDomainEntity.setBusinessAccountInitiatorFeaturerId(newBusinessAccountInitiatorFeaturer.getId());
    }
    featurerService.prepareForStore(newFeaturerId, newFeaturerParams);
    if (!MapUtils.areEqual(dbDomainEntity.getBusinessAccountInitiatorParams(), newFeaturerParams)) {
        changesHelper.add(DomainEntity.Fields.businessAccountInitiatorParams,
                dbDomainEntity.getBusinessAccountInitiatorParams(), newFeaturerParams);
        dbDomainEntity.setBusinessAccountInitiatorParams(newFeaturerParams);
    }
}
```

**После** (6 строк):
```java
public void updateBusinessAccountInitiatorFeaturerId(DomainEntity dbDomainEntity, Integer newFeaturerId,
        HashMap<String, String> newFeaturerParams, ChangesHelper changesHelper) throws ServiceException {
    updateEntityFeaturerField(dbDomainEntity, newFeaturerId, newFeaturerParams,
            DomainEntity::getBusinessAccountInitiatorFeaturerId, DomainEntity::setBusinessAccountInitiatorFeaturerId,
            DomainEntity::getBusinessAccountInitiatorParams, DomainEntity::setBusinessAccountInitiatorParams,
            DomainEntity.Fields.businessAccountInitiatorFeaturerId, DomainEntity.Fields.businessAccountInitiatorParams,
            BusinessAccountInitiator.class, changesHelper);
}
```

### Пример 2: FactoryPipelineStepService.validate (beforeSave)

**До**:
```java
featurerService.checkValid(entity.getFillerFeaturerId(), entity.getFillerParams(), Filler.class);
featurerService.prepareForStore(entity.getFillerFeaturerId(), entity.getFillerParams());
```

**После**:
```java
validateAndPrepareFeaturer(entity.getFillerFeaturerId(), entity.getFillerParams(), Filler.class);
```

---

## 6. Место размещения: `EntitySecureFindServiceImpl`

Добавить в базовый класс (по аналогии с `updateEntityFieldByValue`):

```java
@Autowired
protected FeaturerService featurerService;
```

Оба пакета в рамках cambium-фреймворка (`org.cambium.service` и `org.cambium.featurer`), циклической зависимости не будет.

---

## 7. Оценка влияния

| Метрика | Значение |
|---------|----------|
| Update-методов к замене | 13 |
| Create/validate-фрагментов к замене | 6 |
| Удаляемых строк дублирующего кода | ~150 |
| Новых методов в базовом классе | 2 |
| Исправляемых багов | 8 |
| Риск регрессии | Низкий |

### План миграции

1. Добавить `FeaturerService featurerService` в `EntitySecureFindServiceImpl`
2. Добавить методы `updateEntityFeaturerField` и `validateAndPrepareFeaturer`
3. Заменить по одному сервису, начиная с самого простого
4. После каждого сервиса — запустить тесты
5. Удалить неиспользуемые импорты (`FeaturerEntity` в сервисах, где останется только вызов общего метода)
