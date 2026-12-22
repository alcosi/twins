# PLAN-697-1: Рефакторинг evaluateCondition из сервиса в ConditionEvaluator

## Проблема

В `TwinFieldRuleExecutionService` метод `evaluateCondition` (строка 289) содержит всю логику сравнения (eq, neq, lt, gt, contains, in), хотя:
- `ConditionEvaluator` уже имеет абстрактный метод `evaluate()` (строка 62)
- `TwinClassFieldConditionEntity` уже имеет `conditionEvaluatorFeaturerId` для резолва нужного evaluator'а
- Ни один из 3 наследников (`ConditionEvaluatorValue`, `ConditionEvaluatorParam`, `ConditionEvaluatorDataListOptionExternalId`) не реализует `evaluate()` — только `getConditionDescriptor()`

## План

### Шаг 1. Заменить `Map<UUID, String> contextValues` → `Kit<FieldValue, UUID> contextValues`

Во всех методах `TwinFieldRuleExecutionService`:
- `evaluateFieldRules` — меняет тип контекста
- `evaluateRuleTree`, `evaluateConditionNode` — пробрасывают `Kit<FieldValue, UUID>` дальше
- В `evaluateConditionNode` вместо `contextValues.get(baseTwinClassFieldId)` получаем сразу `FieldValue`
- Убираем вызовы `normalizeValue` при заполнении контекста — `Kit<FieldValue, UUID>` уже содержит сырые значения

### Шаг 2. Перенести `normalizeValue`, `compareNumbers`, `splitValues` в `ConditionEvaluator`

- `normalizeValue` — в базовый `ConditionEvaluator` как `protected` метод. Каждый наследник сам решает, как нормализовать `FieldValue` в строку для сравнения
- `compareNumbers` и `splitValues` — тоже в `ConditionEvaluator` как `protected` утилитные методы (они нужны всем наследникам)

### Шаг 3. Реализовать `evaluate()` в каждом наследнике

Сигнатура уже есть: `evaluate(TwinClassFieldConditionEntity, Properties, FieldValue)`.

- **`ConditionEvaluatorValue`** — нормализует `FieldValue` через `normalizeValue`, затем switch по operator (переносим логику из текущего `evaluateCondition` в сервисе)
- **`ConditionEvaluatorParam`** — аналогично, но берёт значение по ключу `evaluatedParamKey` из params
- **`ConditionEvaluatorDataListOptionExternalId`** — нормализует к externalId опции

### Шаг 4. Изменить `evaluateConditionNode`

Вместо:
```java
String actualValue = contextValues.get(node.condition.getBaseTwinClassFieldId());
return evaluateCondition(actualValue, node.condition);
```

Сделать:
```java
FieldValue fieldValue = contextValues.get(node.condition.getBaseTwinClassFieldId());
ConditionEvaluator evaluator = featurerService.getFeaturer(node.condition.getConditionEvaluatorFeaturerId());
return evaluator.evaluate(node.condition, fieldValue);
```

### Шаг 5. Удалить из `TwinFieldRuleExecutionService`

- `evaluateCondition()`
- `compareNumbers()`
- `splitValues()`
- `normalizeValue()`
- Константы `CONDITION_OPERATOR`, `VALUE_TO_COMPARE_WITH` (уже в `ConditionEvaluator`)

### Шаг 6. Тесты

Юнит-тесты на каждый `evaluate()` + интеграционный на сервис.

## Примечание

`ConditionDescriptor` не трогаем — он остаётся конфигурационным (operator + valueToCompareWith). Рантайм-значение приходит через параметр `FieldValue` в `evaluate()`.
