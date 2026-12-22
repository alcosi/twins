# Протокол экспертной панели — Code Review: checkUpdatePermission owner check

**Дата:** 2026-06-05
**Задача:** Review uncommitted changes in TwinService.checkUpdatePermission — добавление проверки owner business account
**Тип:** Код-ревью / Security review

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot эксперт — *Подключён: правка в Spring Boot сервисе, JPA entities*
- **Олег «Замок»** — Security-архитектор — *Подключён: авторизация, access control, OWASP*

---

## Правка под review

**Файл:** `core/src/main/java/org/twins/core/service/twin/TwinService.java`
**Метод:** `checkUpdatePermission(TwinEntity twinEntity, ApiUser apiUser)`

```diff
 public void checkUpdatePermission(TwinEntity twinEntity, ApiUser apiUser) throws ServiceException {
     if (permissionService.currentUserHasPermission(Permissions.DOMAIN_TWINS_CREATE_ANY))
         return;
+    if (twinEntity.getOwnerBusinessAccountId() != null) {
+        if (!apiUser.isBusinessAccountSpecified() || !apiUser.getBusinessAccountId().equals(twinEntity.getOwnerBusinessAccountId()))
+            throw new ServiceException(ErrorCodeTwins.TWIN_UPDATE_ACCESS_DENIED, "incorrect business account");
+    }
     UUID updatePermissionId = detectUpdatePermissionId(twinEntity);
     if (null == updatePermissionId)
         return;
     boolean hasPermission = permissionService.hasPermission(twinEntity, updatePermissionId);
     if (!hasPermission)
-            throw new ServiceException(ErrorCodeTwins.TWIN_UPDATE_ACCESS_DENIED, apiUser.getUser().logShort() + " does not have permission to edit " + twinEntity.logNormal());
+            throw new ServiceException(ErrorCodeTwins.TWIN_UPDATE_ACCESS_DENIED, apiUser.getUser().logShort() + " does not have permission to edit " + twinEntity.logShort());
 }
```

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** НА ПРОД НЕ СТАВЬ. Пропущена проверка `ownerType.isBusinessAccountLevel()` — создаст регрессию при смене ownerType у twinClass.
**Найденные антипаттерны:**
- Проверка `ownerBusinessAccountId != null` без проверки ownerType — regression risk
- Асимметрия с checkDeletePermission (нет owner-check)
- Нет тестов на новую security-логику
**Ключевой вопрос:** Есть ли в проде twin'ы с ownerType=DOMAIN и непустым ownerBusinessAccountId?

### Игорь «Телескоп»
**Позиция:** Не ставить на прод. Два дефекта: (1) отсутствие ownerType guard, (2) DELETE без owner-check.
**Риски:** Cross-BA коллаборация через permission schema сломается. Несогласованность с READ-моделью.
**Ключевой вопрос:** Есть ли сценарии cross-BA редактирования через permission schema?

### Дмитрий «Бин»
**Позиция:** Не production-ready. NPE-риски отсутствуют, но неконсистентная модель авторизации.
**Найденные антипаттерны:**
- Неконсистентная модель между READ и UPDATE (ownerType не проверяется)
- Разные методы получения BA id (getBusinessAccount().getId() vs getBusinessAccountId())
- Отсутствие User-level ownership проверки (READ проверяет, UPDATE — нет)
**Ключевой вопрос:** Приведёт ли двойной вызов resolve к двум loadDBU?

### Олег «Замок»
**Позиция:** НА ПРОД НЕ РЕКОМЕНДУЮ. Правка закрывает OWASP A01 частично, но создаёт inconsistency.
**OWASP Assessment:** A01 (Broken Access Control) — частично исправляется, DELETE остаётся открытой
**Ключевой вопрос:** Почему DOMAIN_TWINS_CREATE_ANY используется как bypass для UPDATE?

### Точки напряжения (выявлены Навигатором)
1. **Отсутствие ownerType guard** — ВСЕ 4 эксперта считают это блокером
2. **DELETE без owner-check** — ВСЕ 4 эксперта считают это нужно исправить
3. **User-level ownership** — Дмитрий считает нужным, остальные не включили в scope

---

## Раунд 2 — Столкновение

### Повестка
1. ownerType guard — нужен ли? (консенсус: да)
2. DELETE check — в этом PR или следующим?
3. User-level ownership — в scope или нет?

### Дискуссия

**Марина:** «Если вы ставите проверку ownerType, то нужно быть готовым к тому, что DOMAIN_BUSINESS_ACCOUNT_USER не обрабатывается в fillOwner. Это ещё один аргумент за централизацию owner-check.»

**Дмитрий:** «Согласен с ownerType guard. По поводу User-level — это действительно может быть вне scope текущего тикета. Но нужно хотя бы завести тикет на это.»

**Олег:** «DELETE check нужно делать в этом же PR. Нельзя оставлять систему в состоянии 'update защищён, delete — нет'. Это само по себе OWASP A01.»

**Игорь:** «Поддерживаю Олега. Асимметрия CRUD — это не просто технический долг, это security hole.»

### Статус разногласий
- **Консенсус:** ownerType guard обязателен, DELETE check нужен
- **Консенсус:** User-level ownership — вне scope текущего тикета, но нужен отдельный тикет
- **Консенсус:** Проверка данных (SQL query) обязательна перед деплоем

---

## Quality Gates

- [x] Все эксперты высказались (4/4)
- [x] Марина нашла контраргументы: регрессия при смене ownerType, отсутствие тестов
- [x] Антипаттерны проверены: 6 найдено
- [x] Рекомендации конкретные (с кодом и SQL)
- [x] Риски с mitigation strategies
- [x] Разногласия документированы

---

## Синтез

### ВЕРДИКТ: НА ПРОД НЕ СТАВИТЬ

### Ключевые выводы
1. Идея правки — правильная. UPDATE действительно нуждается в проверке владельца, как и READ.
2. Реализация содержит критический дефект — отсутствие ownerType guard, что может вызвать регрессию.
3. NPE-риски отсутствуют благодаря short-circuit evaluation.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Добавить `ownerType.isBusinessAccountLevel()` проверку | **Блокер** | Без этого возможна регрессия для non-BA-level twin'ов | Все 4 эксперта |
| 2 | Проверить данные через SQL-запрос перед деплоем | **Блокер** | Убедиться в отсутствии "грязных" данных | Марина, Игорь |
| 3 | Добавить owner-check в `checkDeletePermission` | **Высокий** | DELETE без owner-check = security hole | Олег, Игорь, Марина |
| 4 | Написать тесты на checkUpdatePermission | **Высокий** | Нет тестов на security-логику | Марина, Дмитрий |
| 5 | Добавить User-level ownership check | Средний | READ проверяет, UPDATE — нет | Дмитрий |

### Исправленный код

```java
public void checkUpdatePermission(TwinEntity twinEntity, ApiUser apiUser) throws ServiceException {
    if (permissionService.currentUserHasPermission(Permissions.DOMAIN_TWINS_CREATE_ANY))
        return;
    if (twinEntity.getTwinClass().getOwnerType().isBusinessAccountLevel()
            && twinEntity.getOwnerBusinessAccountId() != null) {
        if (!apiUser.isBusinessAccountSpecified() || !apiUser.getBusinessAccountId().equals(twinEntity.getOwnerBusinessAccountId()))
            throw new ServiceException(ErrorCodeTwins.TWIN_UPDATE_ACCESS_DENIED, "incorrect business account");
    }
    UUID updatePermissionId = detectUpdatePermissionId(twinEntity);
    if (null == updatePermissionId)
        return;
    boolean hasPermission = permissionService.hasPermission(twinEntity, updatePermissionId);
    if (!hasPermission)
        throw new ServiceException(ErrorCodeTwins.TWIN_UPDATE_ACCESS_DENIED, apiUser.getUser().logShort() + " does not have permission to edit " + twinEntity.logShort());
}
```

### SQL для проверки данных

```sql
SELECT t.id, tc.owner_type, t.owner_business_account_id
FROM twin t
JOIN twin_class tc ON t.twin_class_id = tc.id
WHERE t.owner_business_account_id IS NOT NULL
  AND tc.owner_type NOT IN ('BUSINESS_ACCOUNT', 'DOMAIN_BUSINESS_ACCOUNT');
```

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation |
|------|------------|---------|------------|
| Регрессия при "грязных" данных (ownerType != BA, но ownerBAId заполнен) | Средняя | HIGH — легитимные пользователи теряют доступ | SQL-проверка + ownerType guard |
| DELETE без owner-check | Высокая | HIGH — можно удалить чужой twin | Добавить проверку в checkDeletePermission |
| DOMAIN_TWINS_CREATE_ANY как bypass для UPDATE | Низкая | MEDIUM — naming inconsistency | Переименовать или завести отдельный permission |

### Инсайты
- `fillOwner` не обрабатывает `DOMAIN_BUSINESS_ACCOUNT_USER` в switch — потенциальный баг, заслуживает отдельного расследования
- `checkDeletePermission` использует `logNormal()`, а после правки `checkUpdatePermission` использует `logShort()` — стоит унифицировать

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Правка закрывает реальную дыру, но без ownerType guard создаст новую. Добавить guard, написать тесты, проверить данные — и можно на прод.
- **Игорь «Телескоп»:** Архитектурно верное направление, но реализация хрупкая. Консистентность с READ-моделью обязательна.
- **Дмитрий «Бин»:** NPE-рисков нет, код работает. Но модель авторизации неконсистентна — нужно привести к единообразию.
- **Олег «Замок»:** Security-улучшение частичное. Нужно закрыть и DELETE, и добавить ownerType guard для полного A01 remediation.

---

*Протокол сгенерирован навыком «Экспертная панель»*
