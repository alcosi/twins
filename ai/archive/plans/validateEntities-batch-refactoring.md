# Рефакторинг валидации в `EntitySecureFindService` (вариант B, 2 фазы)

## Context (зачем)

Текущая модель валидации в `EntitySecureFindService`/`EntitySecureFindServiceImpl` провоцирует два дефекта:

1. **Тихий пропуск валидации (острый).** В `EntitySecureFindServiceImpl` `validateEntities` переопределён как `return true` (стр. 347–349, рядом комментарий-признание `// todo somehow force other devs to implement this method...`). Из-за этого `saveSafe(Collection)` → `validateEntitiesAndThrow` → `validateEntities` всегда `true`: массовое сохранение **ничего не валидирует**, если сервис сам не переопределил `validateEntities` (сделали лишь 2 из 151).
2. **N+1 (хронический).** `findEntities` (стр. 114) зовёт `validateEntityAndThrow` по каждой сущности в цикле. `beforeValidateEntities`/`beforeValidateEntity` — мёртвые хуки (0 и 2 тривиальных переопределения).

Цель (выбрано пользователем — **вариант B**): сделать батч-метод `validateEntities` **главным контрактом**, который невозможно «забыть» реализовать; single-entity путь (`validateEntity`) становится производным от батча. Принять разовую миграцию 151 сервиса сейчас, чтобы в будущем принуждение к батчу было встроенным. Две фазы: Phase 1 — корректный механический перенос; Phase 2 — вынесение batch-load из циклов.

## Целевой дизайн

### Интерфейс `EntitySecureFindService` (`core/src/main/java/org/cambium/service/EntitySecureFindService.java`)

```java
// single-entity — теперь DEFAULT, делегирует в батч
default boolean validateEntity(T entity, EntitySmartService.EntityValidateMode mode) throws ServiceException {
    return validateEntities(Collections.singletonList(entity), mode);
}

// батч — теперь ABSTRACT (главный контракт)
boolean validateEntities(Collection<T> entities, EntitySmartService.EntityValidateMode mode) throws ServiceException;

// beforeValidateEntity / beforeValidateEntities — УДАЛИТЬ
```

### Реализация `EntitySecureFindServiceImpl`

- **Удалить** `public abstract boolean validateEntity(...)` (стр. 343–344) — теперь это default из интерфейса.
- **Удалить** override `validateEntities { return true; }` (стр. 347–349) — это и есть корень бага тихого пропуска. `// todo` убрать.
- **Удалить** override `beforeValidateEntities` (стр. 267–270).
- `validateEntityAndThrow` (322), `validateEntitiesAndThrow` (331), `validateEntityAndLog` (257) — **без изменений**: они корректно делегируют.
- **`findEntities` (101–117) — реструктурировать** на одну батч-валидацию: оставить цикл permission-фильтрации с `iterator.remove()`, а после цикла — один вызов `validateEntitiesAndThrow(kit, mode)` вместо per-entity `validateEntityAndThrow` в теле цикла (стр. 114). Это включает N+1-фикс на пути чтения.

### ⚠️ КРИТИЧНОЕ правило (footgun рекурсии)

После инверсии: `validateEntity` (default) → `validateEntities(singletonList)`. Значит, **внутри `validateEntities` КАТЕГОРИЧЕСКИ нельзя писать** `for (e) if (!validateEntity(e)) return false;` — это уйдёт в `StackOverflowError`. Per-entity логика должна быть **инлайнена** в тело цикла `validateEntities`. Правило продублировать Javadoc'ом на обоих методах интерфейса.

## Phase 1 — механический перенос (все 151 сервисов)

Механическое преобразование для **каждого** сервиса, у которого сейчас переопределён только `validateEntity` (~149 сервисов):

**Было:**
```java
@Override
public boolean validateEntity(XEntity entity, Mode mode) throws ServiceException {
    if (entity.getYyyId() == null)
        return logErrorAndReturnFalse(...);
    switch (mode) {
        case beforeSave -> { /* load + checks */ }
    }
    return true;
}
```
**Стало:**
```java
@Override
public boolean validateEntities(Collection<XEntity> entities, Mode mode) throws ServiceException {
    for (XEntity entity : entities) {
        if (entity.getYyyId() == null)
            return logErrorAndReturnFalse(...);   // return false остаётся ранним выходом
        switch (mode) {
            case beforeSave -> { /* тот же load + checks, в теле цикла */ }
        }
    }
    return true;   // финальный return true — ПОСЛЕ цикла
}
```
Правила преобразования: `return false` внутри тела остаётся ранним выходом из метода (короткое замыкание по первому неверному); trailing `return true` переносится за цикл; имя параметра цикла сохранить `entity`. Override `validateEntity` **удаляется** (наследует default). Для тривиальных `return true` (напр. `TwinClassDynamicMarkerService`, `SchedulerService`, `SchedulerLogService`) результат — `validateEntities(...) { return true; }`.

**2 гибридных сервиса — ручной MERGE (не механика):**
- `UserGroupInvolveAssigneeService` — есть `validateEntity` (null-чеки всегда + N+1 `findEntitySafe` в beforeSave) И `validateEntities` (bulk `load(...)` только в beforeSave, без null-чеков). Слить в одну `validateEntities`: per-entity null-чеки в цикле + существующий блок bulk-load перед/после цикла. Удалить `validateEntity`.
- `TwinflowFactoryService` — есть `validateEntity` (per-entity existsBy + N+1 `findEntitySafe`) И `validateEntities` (bulk `findEntitiesSafe` + `existsNone`). Слить аналогично: сохранить все проверки из `validateEntity` (launcher/null/conflict) и bulk-загрузку из `validateEntities`. Удалить `validateEntity`.

**Удалить мёртвые override'ы `beforeValidateEntity`** в `SchedulerService` (стр. 56–59) и `SchedulerLogService` (стр. 46–49) — оба просто зовут `super`.

**Внешние single-entity вызовы (`PermissionService:120,122`, `TwinflowTransitionService:163`, `I18nTranslationService:57`) — БЕЗ правок**: после B `validateEntity` остаётся валидным сигнатурно и работает через singletonList.

## Phase 2 — вынесение batch-load из циклов

Цель: убрать N+1 внутри `validateEntities`, где per-entity логика делает I/O. Кандидаты — grep по пост-Phase-1 телам `validateEntities` на `findEntitySafe(`, `findEntitiesSafe(`, `.load(`, `*.findEntity` **внутри** `for`. Для каждого: поднять загрузку ПЕРЕД циклом через существующий хелпер базового класса `EntitySecureFindServiceImpl.load(Collection, getId, getEntity, setEntity)` (стр. 437) или `findEntitiesSafe(...)`. Шаблон:

```java
@Override
public boolean validateEntities(Collection<XEntity> entities, Mode mode) throws ServiceException {
    if (mode == beforeSave) {
        load(entities, XEntity::getYyyId, XEntity::getYyy, XEntity::setYyy); // 1 bulk-запрос
    }
    for (XEntity entity : entities) { /* только дешёвые in-memory проверки */ }
    return true;
}
```
Точные кандидаты выявляются после Phase 1. Ожидаемый порядок — единицы/десятки сервисов (не 151). 2 гибридных сервиса фактически уже наполовину Phase-2.

## Файлы

**Базовые (правятся точечно):**
- `core/src/main/java/org/cambium/service/EntitySecureFindService.java` — контракт.
- `core/src/main/java/org/cambium/service/EntitySecureFindServiceImpl.java` — удалить 3 метода, реструктурировать `findEntities`.

**По паттерну (~149 сервисов, механика):** все файлы, попадающие под `public boolean validateEntity(` (151 совпадение минус 2 гибридных минус базовый). Репрезентативные: `TwinService`, `TwinClassService`, `TwinflowService`, `PermissionService`, `DraftService`, `AttachmentService`, `FacePG001Service`, `FaceWT001Service` и т.д.

**Ручной merge (2):** `UserGroupInvolveAssigneeService`, `TwinflowFactoryService`.
**Удаление override (2):** `SchedulerService`, `SchedulerLogService`.

## Риски / изменение поведения

1. **`saveSafe(Collection)` начнёт реально валидировать** (раньше — no-op из-за `return true`). Это **исправление**, но может вскрыть латентные ошибки в данных/тестах сервисов, использующих массовое сохранение. Проверить `TwinClassFreezeService:100`, `TwinClassDynamicMarkerService:70` (их `validateEntity` тривиальны → риск минимален).
2. **`findEntities`** валидирует выживший kit одним батчем; denied-сущности (удалённые permission-фильтром) больше не валидируются — приемлемо (они и так выбрасываются).
3. **Короткое замыкание**: `validateEntities` падает на первой неверной сущности (как и текущий default-цикл) — поведение сохранено.
4. **Footgun рекурсии** (см. выше) — обязательно в Javadoc.

## Verification

Сборка требует JDK 21 (по умолчанию `java` = 25, Gradle 8.8 на нём не стартует): `JAVA_HOME="D:\Program Files\Java\jdk-21"`.
- `./gradlew compileJava` — после Phase 1 компилятор гарантированно ловит любой сервис, забывший реализовать `validateEntities` (это и есть проверка полноты миграции).
- `./gradlew test --tests "org.cambium.service.EntityAccessServiceImplLoadKitTest"` — регресс `loadKit` (не должен сломаться).
- `./gradlew test` — полный прогон; внимание на тесты массового сохранения (`saveSafe(Collection)`, `create...List`) — именно там проявится риск №1.
- Точечный smoke: путь чтения списка через `findEntities` (проверить, что валидация выполняется один раз, без per-entity I/O).

## Execution strategy

151 механическая правка — много для ручного passe. Варианты:
- **Пакетно вручную** по пакетам (`twin`, `twinclass`, `twinflow`, `permission`, `face.*`, …) с `compileJava`-чекпойнтом после каждого пакета.
- **Workflow** (fan-out: по одному агенту на пакет, каждый делает механический перенос + локальная компиляция) — требует opt-in пользователя на multi-agent оркестрацию; эффективно для 151 файлов.

Phase 2 — отдельным проходом после зелёного Phase 1, по списку кандидатов из grep.

## Порядок шагов

1. Базовый класс (интерфейс + impl) + Javadoc-предупреждения.
2. 2 ручных merge + 2 удаления `beforeValidateEntity` override.
3. Механика по 149 сервисам (пакетно, с compile-чекпойнтами).
4. `compileJava` (должен быть зелёным → миграция полна).
5. `./gradlew test`.
6. Phase 2: grep-аудит кандидатов, вынесение batch-load.
