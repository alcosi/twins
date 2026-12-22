# Code Review: PR #865 — Integrate and enhance `applyRules` method for field rule processing

**Дата:** 2026-04-29
**PR:** https://github.com/alcosi/twins/pull/865
**Автор:** BreninSul
**Ветка:** TWINS-697 → main
**Масштаб:** 15 коммитов, 11 файлов, +996/-31 строк

---

## Состав экспертной панели

| Эксперт | Роль | Фокус |
|---------|------|-------|
| Марина «Скальпель» | Критик / Devil's Advocate | NPE, инвертированная логика, edge cases |
| Игорь «Телескоп» | Системный аналитик | Архитектура, зависимости, technical debt |
| Дмитрий «Бин» | Java/Spring Boot эксперт | JPA/Hibernate, код-паттерны, тесты |
| Олег «Замок» | Security-архитектор | OWASP, авторизация, null safety |
| Виктор «Секундомер» | Performance-инженер | Hot path, allocation pressure, bottlenecks |
| Тимур «Индекс» | Data Engineer/DBA | Hibernate, N+1, type safety |

---

## Вердикт: PR НЕ ГОТОВ к мержу

Обнаружены **3 критических бага**, которые приведут к падению production. Тестовое покрытие катастрофически недостаточно. Обнаружена фундаментальная проблема: **правила, вероятно, не загружаются перед вызовом `applyRules`**, что делает всю тяжёлую вычислительную работу бесполезной.

---

## Критические баги (блокеры)

### BUG-1: NPE в `isRequired()` — гарантированный краш

**Файл:** `TwinFieldRuleExecutionService.java:96-104`

```java
public boolean isRequired(TwinEntity twin, TwinClassFieldEntity twinClassField) {
    if (twin.getRulesApplyResult() == null)
        log.warn("RulesApplyResult is not set for {} ", twin.getId());
    // Если rulesApplyResult == null, следующая строка выбросит NPE!
    var requiredDetectedByRule = twin.getRulesApplyResult().get(twinClassField.getId());
```

**Impact:** Любой вызов `isRequired()` без предварительного `applyRules()` → HTTP 500. Затронуты: `FieldTyper.validate()`, `TwinRestDTOMapperV2`, `ConditionerFactoryItemTwinFieldsFilledBySearchId`, `checkAllRequired()`.

**Исправление:**
```java
public boolean isRequired(TwinEntity twin, TwinClassFieldEntity twinClassField) {
    if (twin.getRulesApplyResult() == null) {
        log.warn("RulesApplyResult is not set for {} ", twin.getId());
        return Boolean.TRUE.equals(twinClassField.getRequired());
    }
    var requiredDetectedByRule = twin.getRulesApplyResult().get(twinClassField.getId());
    if (requiredDetectedByRule != null)
        return requiredDetectedByRule.getRequired();
    return Boolean.TRUE.equals(twinClassField.getRequired());
}
```

**Эксперты:** Марина, Дмитрий, Олег, Виктор, Тимур — единогласны.

---

### BUG-2: Инвертированная логика в `checkAllRequired()`

**Файл:** `TwinFieldRuleExecutionService.java:82-87`

```java
for (var classField : twinEntity.getTwinClass().getTwinClassFieldKit()) {
    if (isRequired(twinEntity, classField)
            && (!values.containsKey(classField.getId()) || values.get(classField.getId()).isNotEmpty())) {
        //                                                                                  ^^^^^^^^^^^^
        //                                                           ДОЛЖНО БЫТЬ: isEmpty()
        twinEntity.getRulesApplyResult().setAllRequiredFieldsFilled(false);
        return false;
    }
}
```

**Impact:** `isAllRequiredFieldsFilled` возвращает `false` для заполненных required-полей → sketch-тwin никогда не финализируется, валидация не проходит.

**Исправление:** Заменить `isNotEmpty()` на `isEmpty()`:
```java
&& (!values.containsKey(classField.getId()) || values.get(classField.getId()).isEmpty())
```

**Эксперты:** Марина (обнаружила), Дмитрий (подтвердил).

---

### BUG-3: NPE в `ConditionerFactoryItemTwinFieldsFilledBySearchId`

**Файл:** `ConditionerFactoryItemTwinFieldsFilledBySearchId.java:66`

```java
field.getExternalProperties().get("requiredOnAnyMarketplace").equalsIgnoreCase("true")
```

`getExternalProperties()` может вернуть `null`. `.get("requiredOnAnyMarketplace")` может вернуть `null`. Оба → NPE.

**Исправление:**
```java
Map<String, String> extProps = field.getExternalProperties();
boolean requiredByMarketplace = extProps != null
    && "true".equalsIgnoreCase(extProps.getOrDefault("requiredOnAnyMarketplace", "false"));
if (twinFieldRuleExecutionService.isRequired(twin, field) || requiredByMarketplace) {
```

**Эксперты:** Марина, Олег.

---

## Фундаментальная проблема: правила могут не применяться

**Файл:** `TwinFieldRuleExecutionService.java` + цепочка вызовов

Дмитрий «Бин» и Виктор «Секундомер» независимо обнаружили:

1. `evaluateFieldRules()` обращается к `field.getRuleKit()` — transient-поле, которое загружается только через `TwinClassFieldRuleMapService.loadRules()`.
2. `loadRules()` вызывается **только** из `TwinClassFieldRestDTOMapper` (при REST-отображении правил).
3. В hot path (`TwinRestDTOMapperV2.map()`, `TwinService.validateFieldsOnCreate()`) `loadRules()` **не вызывается**.
4. Без `loadRules()` → `ruleKit == null` → `evaluateFieldRules` получает пустой список правил → `required = field.getRequired()` (дефолт из БД).
5. Итог: вся работа `applyRules` (аллокации, сортировка, нормализация) делается **вхолостую**, правила никогда не проверяются.

**Требуется:** Добавить загрузку `ruleKit` (и `conditionKit`) перед вызовом `applyRules` во всех точках интеграции.

---

## Высокие проблемы

### HIGH-1: `rulesApplyResult` не сбрасывается в `resetTransientState()`

**Файл:** `TwinEntity.java:597-651`

Метод `resetTransientState()` сбрасывает ~35 transient-полей, но **не сбрасывает** `rulesApplyResult` и `twinFieldsRequirement`. При переиспользовании TwinEntity (clone, detach/reattach, кеш) — stale-результат.

**Эксперт:** Игорь.

---

### HIGH-2: N+1 при `Hibernate.unproxy()` в `loadRules()`

**Файл:** `TwinClassFieldRuleMapService.java:94-100`

`Hibernate.unproxy()` внутри stream триггерит отдельный SELECT для каждого правила. Для поля с 10 правилами — 10 дополнительных запросов.

**Исправление:** Добавить `@EntityGraph(attributePaths = {"twinClassFieldRule"})` к `findByTwinClassFieldIdIn()`:
```java
@EntityGraph(attributePaths = {"twinClassFieldRule"})
List<TwinClassFieldRuleMapEntity> findByTwinClassFieldIdIn(Collection<UUID> fieldIds);
```

**Эксперты:** Дмитрий, Тимур.

---

### HIGH-3: Thread safety — check-then-act race condition

**Файл:** `TwinFieldRuleExecutionService.java:63-68, 70-75`

```java
if (twinEntity.getRulesApplyResult() == null) {
    twinEntity.setRulesApplyResult(applyRules(values));
}
```

Два потока могут одновременно видеть `null` и оба начать `applyRules()`. Нет `volatile`, нет `synchronized`.

**Эксперты:** Дмитрий, Олег.

---

### HIGH-4: Entity layering violation

**Файл:** `TwinEntity.java:455`

`TwinEntity` (DAO) импортирует `TwinFieldRuleExecutionService` (Service) — обратная зависимость, нарушающая слоистую архитектуру.

**Рекомендация:** Вынести `RulesApplyResult` в отдельный класс в package `domain` или `dto`.

**Эксперты:** Игорь, Тимур.

---

### HIGH-5: `RulesApplyResult.EMPTY` — mutable singleton без `final`

**Файл:** `TwinFieldRuleExecutionService.java:464`

```java
public static RulesApplyResult EMPTY = new RulesApplyResult();  // не final!
```

Любой код может переназначить `EMPTY = null` или вызвать `EMPTY.add(...)` — модифицирует глобальный синглтон.

**Эксперт:** Марина, Дмитрий.

---

## Средние проблемы

### MED-1: Performance — `applyRules` вызывается для каждого twin в списке

**Файл:** `TwinRestDTOMapperV2.java:58-61`

`map()` вызывается в цикле для каждого twin. `applyRules()` создаёт ~4800 объектов на twin (100 полей × 5 правил × 3 условия). Для 1000 twins → ~4.8 млн объектов за один HTTP-запрос.

**Рекомендация:** Batch-обработка в `beforeCollectionConversion()`.

**Эксперт:** Виктор.

---

### MED-2: Unsafe cast в `sortValuesByDependency()`

**Файл:** `TwinFieldRuleExecutionService.java:107-108`

```java
if (values.size() < 2) return (List<FieldValue>) values;
```

Если `values` — `HashSet`, будет `ClassCastException`.

**Исправление:** `return new ArrayList<>(values);`

**Эксперты:** Дмитрий, Тимур.

---

### MED-3: O(n²) в circular dependency fallback

**Файл:** `TwinFieldRuleExecutionService.java:161`

`sorted.contains(v)` для `ArrayList` — O(n). В цикле — O(n²).

**Исправление:** Использовать `HashSet<UUID> processed`.

**Эксперты:** Марина, Дмитрий, Виктор.

---

### MED-4: Security — IDOR при создании правил

`TwinClassFieldRuleService.createRules()` не проверяет, что `dependentTwinClassFieldIds` принадлежат текущему домену. Пользователь домена A может модифицировать правила домена B.

**Эксперт:** Олег.

---

### MED-5: Security — `isEntityReadDenied()` возвращает `false`

`TwinClassFieldRuleService` и `TwinClassFieldRuleMapService` всегда возвращают `false` из `isEntityReadDenied()` — полный bypass проверки прав на чтение.

**Эксперт:** Олег.

---

### MED-6: Закомментированный код

**Файл:** `TwinClassFieldRuleMapService.java:104`

```java
// twinClassFieldRuleExecutionService.applyRules(needLoad, null);
```

Мёртвый код, указывающий на незавершённую интеграцию.

---

## Низкие проблемы

- **Kit.EMPTY — raw type** (Тимур): `Collections.EMPTY_LIST` → `Collections.emptyList()`, добавить generic method `emptyKit()`
- **Магические строки**: `"conditionOperator"`, `"valueToCompareWith"` — вынести в константы
- **Log injection risk**: `compareNumbers()` логирует пользовательские данные
- **Integration test**: 20+ `@MockBean` — антипаттерн, медленный старт контекста
- **`ddl-auto=create`** вместо Flyway в тестах — схема отличается от production
- **Dead code**: `twinFieldsRequirement` в TwinEntity нигде не используется

---

## Качество тестов — НЕДОСТАТОЧНО

| Метрика | Значение | Оценка |
|---------|----------|--------|
| Unit-тестов на TwinFieldRuleExecutionService | 2 | Недопустимо для 488 строк |
| Покрытие операторов условия | 0 из 6 | Не протестирован ни один оператор |
| Покрытие normalizeValue | 0 из 10+ типов | Не протестировано |
| Покрытие condition tree | 0 | Не протестировано |
| Покрытие циклических зависимостей | 0 | Не протестировано |
| Integration-тестов | 2 (только Hibernate.unproxy) | Тестируют инфраструктуру, не логику |

**Ни один из трёх критических багов не был бы пойман существующими тестами.**

**Минимум необходимых тестов (20-30):**
- `evaluateCondition` для каждого оператора (eq, neq, lt, gt, contains, in) — позитивные и негативные
- `buildConditionTree` с AND/OR/LEAF, вложенные деревья
- `sortValuesByDependency` с циклами
- `normalizeValue` для каждого типа FieldValue
- `isRequired` — fallback при `rulesApplyResult == null`
- `checkAllRequired` — позитивный, негативный, edge cases
- `applyRules` — поля с зависимостями
- `ConditionerFactoryItemTwinFieldsFilledBySearchId` — null externalProperties

---

## Карта рисков

| Риск | Серьёзность | Вероятность | Эксплуатация |
|------|-------------|-------------|--------------|
| NPE в `isRequired()` | CRITICAL | 100% | При любом запросе без предварительного applyRules |
| Инвертированная логика `checkAllRequired` | CRITICAL | 100% | При финализации sketch или валидации |
| NPE в ConditionerFactoryItem | HIGH | Высокая | При любом поле без externalProperties |
| Правила не применяются (ruleKit не загружен) | CRITICAL | Высокая | При GET twin через API |
| Stale rulesApplyResult | HIGH | Средняя | При clone/reattach TwinEntity |
| Thread race condition | HIGH | Низкая | При parallel processing |
| IDOR при создании правил | HIGH | Средняя | Требует пермишен, но нарушает изоляцию |
| Performance degradation | MEDIUM | Высокая | При batch-запросах с большим числом twins |

---

## Рекомендации (приоритизированные)

### P0 — До мержа (блокеры)

1. Исправить NPE в `isRequired()` — добавить early return при `rulesApplyResult == null`
2. Исправить инвертированную логику в `checkAllRequired()` — `isNotEmpty()` → `isEmpty()`
3. Исправить NPE в `ConditionerFactoryItemTwinFieldsFilledBySearchId` — null-safe externalProperties
4. Добавить загрузку `ruleKit` + `conditionKit` перед вызовом `applyRules` во всех точках
5. Добавить `rulesApplyResult = null` в `resetTransientState()` и `resetLoadedFields()`

### P1 — В течение спринта

6. Добавить `@EntityGraph(attributePaths = {"twinClassFieldRule"})` к `findByTwinClassFieldIdIn()`
7. Расширить unit-тесты: минимум 20 тестов на `TwinFieldRuleExecutionService`
8. Исправить unsafe cast в `sortValuesByDependency()` — `new ArrayList<>(values)`
9. Сделать `RulesApplyResult.EMPTY` final
10. Удалить закомментированный код

### P2 — В течение квартала

11. Вынести `RulesApplyResult` в `domain` package — устранить DAO→Service зависимость
12. Batch `applyRules` для коллекций twins
13. Добавить метрики (Micrometer): время выполнения, количество правил, cache hits
14. Refactor `normalizeValue` через Strategy Pattern / Visitor
15. Реализовать `isEntityReadDenied()` в сервисах правил

---

*Отчёт сформирован экспертной панелью: Марина «Скальпель», Игорь «Телескоп», Дмитрий «Бин», Олег «Замок», Виктор «Секундомер», Тимур «Индекс». Модератор: Алексей «Навигатор».*

---

## Повторная проверка (2026-04-29, после фиксов)

### Статус исправлений

| # | Проблема | Статус |
|---|---------|--------|
| BUG-1 | NPE в `isRequired()` | **FIXED** — fallback на `getRequired()` |
| BUG-2 | Инвертированная логика `checkAllRequired` | **FIXED** — `isEmpty()` |
| BUG-3 | NPE в ConditionerFactoryItem | **FIXED** — null-safe extProps |
| HIGH-1 | `fieldRulesApplyResult` не сбрасывается | **NOT FIXED** — отсутствует в `resetTransientState()` |
| HIGH-2 | N+1 при `Hibernate.unproxy()` | **FIXED** — unproxy убран, loadRules + loadConditions |
| HIGH-4 | Entity layering | **FIXED** — классы в `domain.field.rule` |
| HIGH-5 | EMPTY mutable singleton | **FIXED** — `final` |
| MED-2 | Unsafe cast sortValues | **FIXED** — instanceof проверка |
| MED-3 | O(n²) circular deps | **FIXED** — HashSet processed |
| MED-6 | Закомментированный код | **FIXED** |
| — | Магические строки | **FIXED** — константы |
| — | Dead code twinFieldsRequirement | **FIXED** |
| — | ruleKit/conditionKit не загружался | **FIXED** — `loadRules(..., true)` |

### Оставшиеся проблемы

1. **`fieldRulesApplyResult` не сбрасывается в `resetTransientState()`** — stale-кэш при переиспользовании TwinEntity (clone, detach/reattach)
2. **`FieldRulesApplyResult.EMPTY` mutable** — `final`, но `checkAllRequired()` может вызвать `setAllRequiredFieldsFilled(false)` на `EMPTY`, мутируя синглтон для всех потоков

---

## Третья перепроверка (2026-04-29, после第二轮 фиксов)

### Статус исправлений (актуально)

| # | Проблема | Статус |
|---|---------|--------|
| BUG-1 | NPE в `isRequired()` | **FIXED** |
| BUG-2 | Инвертированная логика `checkAllRequired` | **FIXED** |
| BUG-3 | NPE в ConditionerFactoryItem | **FIXED** |
| HIGH-1 | `fieldRulesApplyResult` не сбрасывается в `resetTransientState()` | **FIXED** — добавлен сброс |
| HIGH-2 | N+1 при `Hibernate.unproxy()` | **FIXED** |
| HIGH-4 | Entity layering violation | **FIXED** — `domain.field.rule` |
| HIGH-5 | `EMPTY` mutable singleton | **FIXED** — `final` |
| MED-2 | Unsafe cast sortValues | **FIXED** |
| MED-3 | O(n²) circular deps | **FIXED** |
| MED-6 | Закомментированный код | **FIXED** |

### Архитектурные улучшения (обнаружены в этой проверке)

- **Strategy Pattern через `ConditionEvaluator`** — извлечён абстрактный featurer (`TYPE_45`), условия плагинируемые
- **`ConditionNode` перенесён в `domain.field.rule`** — чистая слоистая архитектура
- **`contextValues` типизирован как `Map<UUID, FieldValue>`** — эвалуаторы получают полноценные объекты

### Новая находка: BUG-4 — оператор `contains` работает как `eq`

**Файл:** `ConditionEvaluator.java:97-100`

```java
case contains:
    if (actualValue == null)
        return false;
    return Strings.CI.equals(actualValue, expected);
```

`Strings.CI.equals` делает equality check, а не substring contains. Оператор `contains` работает идентично `eq`.

**Исправление:**
```java
case contains:
    if (actualValue == null)
        return false;
    return StringUtils.containsIgnoreCase(actualValue, expected);
```

### Оставшиеся замечания

1. **`FieldRulesApplyResult.EMPTY` mutable** — `final`, но `checkAllRequired()` может вызвать `setAllRequiredFieldsFilled(false)` на `EMPTY`, мутируя синглтон для всех потоков
2. **Тестовое покрытие** — 2 теста на 480+ строк (сервис + ConditionEvaluator). Ни один оператор условия не покрыт

### Вердикт

Все ранее найденные критические баги и высокие проблемы — **исправлены**. Архитектура значительно улучшена (Strategy Pattern, domain package extraction). Обнаружен один новый баг (`contains` оператор). После исправления `contains` — можно мержить.

---

## MED-1: Детальный анализ аллокаций

### Формула аллокаций на 1 twin

```
A_twin = 16 + F × (7.3 + 4R + 2RC)  объектов
```

F = кол-во полей, R = правил/поле, C = условий/правило.

### Таблица аллокаций по методам

#### `applyRulesOnValues` — на 1 twin

| Объект | Кол-во | Где |
|--------|--------|-----|
| ArrayList (toList для loadRules) | 1 | :56 |
| HashMap (contextValues) | 1 | :57 |
| FieldRulesApplyResult + Kit internals | 2 | :64 |
| normalizeValue String allocations | ~0.3F | :61 |

#### `sortValuesByDependency` — на 1 twin (F ≥ 2)

| Объект | Кол-во | Где |
|--------|--------|-----|
| Stream pipeline | 1 | :127-130 |
| LinkedHashMap (valueMap) | 1 | :130 |
| HashMap (dependencies) | 1 | :133 |
| HashMap (inDegree) | 1 | :134 |
| HashSet (dep values per field) | F | :136 |
| HashSet (deps per field) | F | :143 |
| Integer autobox (inDegree) | F | :137 |
| LinkedList (queue) | 1 | :158 |
| ArrayList (sorted) | 1 | :163 |
| HashSet (processed) | 1 | :164 |

#### `evaluateFieldRules` — на 1 поле

| Объект | Кол-во | Где |
|--------|--------|-----|
| FieldRuleOutputBuilder (Lombok) | 1 | :200 |
| FieldRuleOutput | 1 | :200 |
| HashMap (descriptor) | 1 | :204 |
| ArrayList (rules copy) | 1 | :206 |
| Comparator lambda | 1 | :209 |

#### `buildConditionTree` — на 1 правило (доминатор)

| Объект | Кол-во | Где |
|--------|--------|-----|
| HashMap (nodesById) | 1 | :386 |
| ConditionNode | C | :388 |
| ArrayList (children per node) | C | ConditionNode:475 |
| ArrayList (roots/leaves) | 1 | :391/:407 |
| ConditionNode (root AND) | 1 | :412 |

### Сценарии

| Метрика | Реалистичный (N=50, F=20, R=2, C=1) | Худший (N=200, F=50, R=5, C=3) |
|---------|--------------------------------------|--------------------------------|
| Объектов/twin | ~402 | ~2 881 |
| Всего объектов | **~20 100** | **~576 200** |
| Heap | ~419 KB | ~14 MB |
| Alloc rate @ 100 RPS | 42 MB/s (умеренная) | **1.4 GB/s (критическая)** |
| Minor GC frequency | каждые ~2-3 сек | каждые ~0.07 сек |

### Доминирующий аллокатор

`buildConditionTree` — **78% всех аллокаций** в худшем случае. Деревья ConditionNode перестраиваются заново при каждом HTTP-запросе, хотя зависят только от метаданных правила (не меняются между запросами).

### Топ-3 оптимизации

**1. Кэшировать ConditionNode-дерево** → экономия до **78%** (450K объектов в worst case)
```java
// В TwinClassFieldRuleEntity:
@Transient private transient List<ConditionNode> cachedConditionTree;
```

**2. Кэшировать отсортированные правила** → экономия F ArrayList + F Comparator на twin

**3. Early exit в sortValuesByDependency** → при отсутствии зависимостей — 0 аллокаций вместо 10+2F

**После оптимизаций #1-#3:** 576K → ~50K объектов (−91%)
