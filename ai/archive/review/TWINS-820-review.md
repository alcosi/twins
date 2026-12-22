# Code Review: PR-997 — TWINS-820: split filler for fill custom basic user field

**Автор:** alextur94
**Дата:** 2026-05-20
**Вердикт:** REQUEST CHANGES (требует доработки)

---

## Состав экспертной панели

| Эксперт | Роль | Специализация |
|---------|------|---------------|
| Алексей «Навигатор» | Модератор | Фасилитация, синтез |
| Марина «Скальпель» | Критик / Devil's Advocate | Скрытые риски, pre-mortem |
| Игорь «Телескоп» | Системный аналитик | Зависимости, trade-offs, NFR |
| Дмитрий «Бин» | Java/Spring Boot архитектор | Код-ревью, паттерны, антипаттерны |
| Олег «Замок» | Security-архитектор | OWASP, Zero Trust, input validation |

---

## Суть изменений

PR разделяет `FillerBasicsFieldFromTwinField` (featurer ID_2344) на два компонента:
1. **FillerBasicsFieldFromTwinField** (ID_2344) — сужен до text fields (name/description) и user fields по системным fieldId (assignee/creator). Удалён параметр `dstBasicsUser`.
2. **FillerBasicsFieldUserFromTwinField** (ID_2353, НОВЫЙ) — маппинг произвольного user-поля на basics (assignee/creator) через обязательный параметр `dstBasicsUserFiledName`.

**Файлы:** 4 изменённых файла, +89/-74 строк, net +15 строк.

---

## Что сделано хорошо

- **SRP:** Разделение God-like filler на два целевых — правильное архитектурное решение
- **Явный параметр:** `dstBasicsUserFiledName` обязательный (не optional), устраняет неоднозначность
- **Оба варианта user-полей:** Новый filler обрабатывает и `FieldValueUser`, и `FieldValueUserSingle`
- **Структура нового класса:** Чистые статические методы `extractSingleUser`, `applyUserToOutputBasics`
- **Pattern matching switch (Java 21):** Идиоматично для проекта

---

## Критические находки

### 1. BLOCKER: NPE при `fieldValue == null` в модифицированном filler 2344

**Файл:** `FillerBasicsFieldFromTwinField.java`

Удалена проверка `fieldValue == null` перед `switch(fieldValue)`. Pattern matching switch в Java 21 выбрасывает `NullPointerException` при null-аргументе.

```java
// Было:
if (fieldValue == null) {
    throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, ...);
}

// Стало: проверка удалена, switch(fieldValue) → NPE при null
```

**Серьёзность:** Production NPE в pipeline обработки.

**Рекомендация:** Использовать `case null` в switch (Java 21):
```java
switch (fieldValue) {
    case null -> throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, ...);
    case FieldValueText fieldValueText -> ...
    case FieldValueUser fieldValueUser -> ...
    default -> ...
}
```

---

### 2. BLOCKER: Опечатка `dstBasicsUserFiledName` в имени параметра

**Файл:** `FillerBasicsFieldUserFromTwinField.java`, строка 34

```java
public static final FeaturerParamBasicsTwinBasicField dstBasicsUserFiledName = ...
//                                                   ^^^^^^^^ Filed вместо Field
```

Имя параметра featurer записывается в БД как ключ конфигурации (`featurer_params`). После деплоя и создания записей — переименование потребует data migration. Это forever-долг, который будет виден в админке, SQL-конфигурациях, документации.

**Рекомендация:** Исправить на `dstBasicsUserFieldName` до мержа.

---

### 3. BLOCKER: Удалена обработка `FieldValueUserSingle` из filler 2344

**Файл:** `FillerBasicsFieldFromTwinField.java`

Из switch убран `case FieldValueUserSingle`. Базовые user-поля (assignee/creator/owner) используют `FieldTyperBaseUserField`, который десериализуется как `FieldValueUserSingle` (это документировано в удалённом комментарии). Если существующие конфигурации используют filler 2344 с базовыми user-полями — pipeline сломается с `TWIN_CLASS_FIELD_INCORRECT_TYPE`.

**Серьёзность:** Breaking change для существующих конфигураций в runtime.

**Рекомендация:**
- Либо вернуть обработку `FieldValueUserSingle` в filler 2344
- Либо проверить, что в БД нет конфигураций filler 2344 с user-полями
- Либо подготовить data migration для перевода конфигураций на новый filler 2353

---

### 4. HIGH: Silent `return null` вместо ошибки при неизвестном fieldId

**Файл:** `FillerBasicsFieldFromTwinField.java`, методы `handleTextField` и `handleUserField`

Старый код выбрасывал `ServiceException(FACTORY_PIPELINE_STEP_ERROR, ...)` с информативным сообщением. Новый код молча возвращает `null`:
- `fieldName` в логе будет `null` — неинформативно
- Pipeline «успешно» завершается без заполнения поля
- Ошибочная конфигурация featurer не будет обнаружена

**Серьёзность:** Silent failure — один из самых опасных паттернов в production.

**Рекомендация:** Вернуть exception или хотя бы `log.warn()` при неизвестном fieldId.

---

### 5. HIGH: Удалена валидация пустого текстового значения

**Файл:** `FillerBasicsFieldFromTwinField.java`, метод `handleTextField`

Старый код:
```java
if (fieldValueText.getValue() == null || fieldValueText.getValue().isBlank()) {
    throw new ServiceException(ErrorCodeTwins.TWIN_CLASS_FIELD_VALUE_REQUIRED, ...);
}
```
Новый код: проверка удалена. Теперь можно `setName(null)` или `setName("")`.

**Серьёзность:** Regression в валидации данных. Возможна запись невалидных данных.

---

## Дополнительные находки

### 6. MEDIUM: Проверка `dstUserBasic == null` отсутствует в новом filler

В `FillerBasicsFieldUserFromTwinField` параметр `dstBasicsUserFiledName` не помечен как `optional=true`, но `FeaturerParamBasicsTwinBasicField.extract()` может вернуть `null` при пустом значении. `switch(null)` по enum вызовет NPE.

**Рекомендация:** Добавить explicit проверку:
```java
if (dstUserBasic == null) {
    throw new ServiceException(ErrorCodeTwins.FACTORY_PIPELINE_STEP_ERROR, "dstBasicsUserFiledName is required");
}
```

### 7. MEDIUM: Orphaned featurer id=2352

Миграция `V1.4.260.02` переименована в `V1.4.260.xx` с заменой ID 2352→2353. Если миграция 260.02 уже выполнялась на стендах — в БД осталась мусорная запись с id=2352.

### 8. MEDIUM: Дублирование кода

`extractSingleUser` в новом filler практически идентичен `extractSingleUserOrThrow` из `FillerBasicsAssigneeFromContext`. Стоит вынести в общий утилитный метод.

### 9. LOW: Cross-tenant user assignment (наследуемый)

Filler не верифицирует, что `UserEntity` из fieldValue принадлежит текущему тенанту. Это наследуемая проблема архитектуры, не введённая этим PR, но стоит отметить.

### 10. LOW: Нет unit-тестов

Нет тестов ни для старого, ни для нового filler. При рефакторе такого уровня тесты критически важны.

---

## Вопросы к автору PR

1. **Обратная совместимость:** Есть ли в проде конфигурации filler 2344, передающие `FieldValueUserSingle` (базовые user-поля assignee/creator)?
2. **Null-проверка:** Почему удалена проверка `fieldValue == null`? Это намеренно (lookupFieldValue гарантированно не null) или oversight?
3. **Silent return null:** Это design decision (canBeOptional = true → тихо пропускать) или oversight?
4. **Миграция:** Какой номер версии будет присвоен `V1.4.260.xx` при деплое?

---

## Карта согласий и разногласий

| Тема | Марина | Игорь | Дмитрий | Олег | Консенсус |
|------|--------|-------|---------|------|-----------|
| Опечатка `FiledName` | BLOCKER | BLOCKER | BLOCKER | Важно | **Полный** |
| NPE при null fieldValue | BLOCKER | BLOCKER | BLOCKER | BLOCKER | **Полный** |
| Удалён `FieldValueUserSingle` | КРИТИЧНО | КРИТИЧНО | КРИТИЧНО | КРИТИЧНО | **Полный** |
| Silent return null | КРИТИЧНО | HIGH | HIGH | СРЕДНИЙ | **Полный** |
| Валидация текста удалена | HIGH | HIGH | HIGH | — | **Полный** |
| dstUserBasic null check | СРЕДНЕ | — | — | КРИТИЧНО | Частичный |
| Тесты нужны | — | СРЕДНЕ | Желательно | — | Частичный |
| Неполный split | — | СРЕДНЕ | — | — | Только Игорь |

---

## Рекомендации (по приоритету)

### Обязательные (блокируют approve)

1. Исправить опечатку `dstBasicsUserFiledName` → `dstBasicsUserFieldName`
2. Вернуть null-проверку в `FillerBasicsFieldFromTwinField.fill()` (через `case null` или if)
3. Вернуть обработку `FieldValueUserSingle` в filler 2344 или подтвердить отсутствие конфликтующих конфигураций
4. Добавить проверку `dstUserBasic == null` в новом filler

### Настоятельно рекомендуемые

5. Заменить `return null` на exception или `log.warn()` при неизвестном fieldId
6. Вернуть валидацию null/blank текста в `handleTextField`

### Желательные

7. Добавить unit-тесты для обоих filler
8. Вынести `extractSingleUser` в общий утилитный метод
9. Рассмотреть tenant-check для извлечённого `UserEntity`

---

## OWASP-оценка

| # | OWASP Top 10 | Риск | Комментарий |
|---|---|---|---|
| A01 | Broken Access Control | НИЗКИЙ | Silent failure → незаполненный assignee → влияние на permissions |
| A04 | Insecure Design | СРЕДНИЙ | Silent return null при неизвестном fieldId — insecure by design |
| A05 | Security Misconfiguration | НИЗКИЙ | dstUserBasic может быть null → NPE в runtime |

---

*Отчёт подготовлен экспертной панелью: Алексей «Навигатор», Марина «Скальпель», Игорь «Телескоп», Дмитрий «Бин», Олег «Замок».*
