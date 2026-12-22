# Протокол экспертной панели — code review TWINS-945

**Дата:** 2026-12-10
**Задача:** Ревью ветки TWINS-945 (коммит 39feecf63 «TWINS-945: system user group bootstap», 19 файлов vs main) перед мержем в main
**Тип:** Код-ревью (bootstrap грантов системных user group + снятие легаси-пар MANAGE)

**Вердикт панели: НЕ MERGE в текущем виде — 5/5.** Один P0-блокер, один HIGH, снимаются точечными фиксами (см. Рекомендации B1–B3). После фиксов направление получает безусловную поддержку панели.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (основной контекст)
- **Марина «Скальпель»** — критик / Devil's Advocate (Red Team, pre-mortem)
- **Игорь «Телескоп»** — системный аналитик (зависимости, NFR/ATAM)

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *подключён: Spring Boot/JPA-механика реконсиляции*
- **Олег «Замок»** — security — *подключён: permission-модель, threat model*
- **Тимур «Индекс»** — БД — *подключён: схема, триггеры материализации, транзакции*

Раунд 1 выполнялся пятью изолированными субагентами параллельно; Раунды 2–3 — в общем контексте.

---

## Суть изменения (что ревьюется)

1. `SystemEntityBootstrapService` при старте (`ApplicationReadyEvent`): upsert системных групп DOMAIN_ADMIN / DOMAIN_ADMIN_VIEWER + **реконсиляция** `permission_grant_global`: канонический набор считается чисто из кода (`SYSTEM_USER_GROUPS` × `SYSTEM_PERMISSIONS`), затем insert missing + delete stale (включая дубли).
2. В `SYSTEM_PERMISSIONS` добавлены 15 недостающих permissions (TWIN_LINK/TWIN_POINTER/TWIN_VALIDATOR, секции 0058–0060, i18n 0012-124c…1269).
3. Из 14 аннотаций `@ProtectedBy` убраны легаси-пары `{X_MANAGE, action}` → action-only.
4. Новый документ `docs/conventions/permission_convention.md` + регистрация в `docs/README.md`.

---

## Найденные проблемы в коде (сводная таблица)

| # | Sev | Проблема | Локация | Кто нашёл |
|---|-----|----------|---------|-----------|
| 1 | **P0/BLOCKER** | В `SYSTEM_PERMISSIONS` нет 14 живых permissions: ATTACHMENT_RESTRICTION ×5, RESOURCE ×5, STORAGE ×4. Миграции V1.4.364.03/391.01/402.01 (уже в main) вставили их и програнтовали DOMAIN_ADMIN → delete-stale отзовёт все 14 при первом рестарте → 403 на всём Resource/Storage/AttachmentRestriction API, включая `ResourceDeleteController`, который эта же ветка гейтит `RESOURCE_DELETE` (PR отзывает permission, которым сам же гейтит). Viewer дополнительно теряет `ATTACHMENT_RESTRICTION_VIEW` | `SystemEntityBootstrapData.java` (список обрывается секцией 0060) | Марина (сверка enum↔список), Игорь (разбор миграций), Дмитрий (скриптовая сверка 178 id); верифицировано Навигатором |
| 2 | **HIGH** | Runner ловит только `ServiceException`; `DataIntegrityViolationException` (гонка параллельного старта, unique index V1.4.170.03), `DataAccessException` и прочие RuntimeException валят старт — вопреки собственному javadoc «bootstrap failure MUST NOT abort application startup» | `SystemEntityBootstrapRunner.java:44` | Тимур, Марина (P2-6), Игорь (HIGH), Дмитрий (HIGH) |
| 3 | **MEDIUM** | Молчаливый откат продукт-решения TWINS-930: V1.4.358.16 намеренно выдала viewer'у section-MANAGE (TWIN_LINK/TWIN_POINTER/FACTORY_MULTIPLIER_PARAM/ATTACHMENT_RESTRICTION_MANAGE); VIEW_ONLY-правило их снесёт без упоминания → viewer теряет MANAGED-режимы мапперов, FactoryUsages, SQL-экспорты | `isGrantedByRule`, `SystemEntityBootstrapData.java:677` | Марина (P1-3), Игорь (MEDIUM), Тимур, Олег (MED) |
| 4 | **MEDIUM** | Breaking change для кастомных групп с MANAGE-only на 14 эндпоинтах (OR-семантика: снятие MANAGE = сужение) — без backfill-аудита и release note | 14 контроллеров + FactoryUsagesMode | Марина (P1-4), Игорь (MEDIUM), Олег |
| 5 | **MEDIUM** | Аудит ревока вслепую: один INFO с агрегатами; имена отозванных (userGroupId, permissionId) не видны | `SystemEntityBootstrapService.java:369-370` | Олег (MED), Дмитрий (MEDIUM), Марина (P3-7), Игорь (условие 5) |
| 6 | **MEDIUM** | Нет атомарности реконсиляции: 3 отдельные транзакции (read → saveAll → deleteAllById); падение между insert/delete оставляет избыток прав до рестарта (направление безопасное, рестарт долечивает) | `SystemEntityBootstrapService.java:333-371` | Дмитрий, Марина (P2-6), Олег (TransactionTemplate) |
| 7 | **MEDIUM** | `ALL_SYSTEM_USER_GROUPS_SET` захардкожен вместо вывода из `SYSTEM_USER_GROUPS`; добавление третьей группы без правки сета = стабильный отказ старта со 2-го рестарта | `SystemIds.java:63` | Марина (P2-5) |
| 8 | **MEDIUM** | 0 тестов на логику, удаляющую прод-гранты (550 файлов в core/src/test, 0 по bootstrap); инвариант enum↔SYSTEM_PERMISSIONS не проверяется ничем — дрейф случался 3+ раза | `core/src/test` | Дмитрий (главный антипаттерн), Марина (P3-10), Олег (LOW-MED), Игорь (LOW) |
| 9 | **LOW** | `FactoryUsagesMode` SHORT/DETAILED (read) гейтится `FACTORY_UPDATE` — противоречит таблице конвенции «read → {X_MANAGE, X_VIEW}»; FACTORY_VIEW существует | `FactoryUsagesMode.java:15-18` | Игорь (п.6), Марина (Раунд 2) |
| 10 | **LOW** | Дока расходится с механизмом: «adding the permission to the `Permissions` enum automatically grants it» — фактически грант даёт запись в `SYSTEM_PERMISSIONS`; именно это расхождение породило P0 №1 (три фичи добавили enum+миграцию, минуя список). Javadoc grant-рула описывает несуществующую реализацию с запросом к БД | `docs/conventions/permission_convention.md:51-53`; `SystemEntityBootstrapData.java:652-656` | Дмитрий (п.7), Марина |
| 11 | **LOW** | i18n-merge затирает соседние колонки: `collectI18n` не заполняет `name`/`key` у I18nEntity и `usageCounter` у перевода → merge пишет name=null, usage_counter=0; плюс осиротевшие i18n от миграций (~60 строк). Преемственный паттерн (статусы/ поля страдали так же) | `SystemEntityBootstrapService.java:208-217` | Дмитрий (п.6), Марина (P3-8) |
| 12 | **LOW** | `deleteAllById` = SELECT+DELETE на каждый id + row-trigger на строку; bulk-альтернатива — `deleteAllByIdInBatch` / derived delete | `SystemEntityBootstrapService.java:367` | Дмитрий (п.5), Тимур (приемлемо) |
| 13 | **LOW** | Нет enforced-контроля изменений файлов прав: `.github/CODEOWNERS` отсутствует; один слитый PR расширяет супер-админов всех доменов | репозиторий | Олег (MED) |
| 14 | **INFO** | Pre-existing, вне ветки: `USER_MANAGE` → ввод любого юзера в DOMAIN_ADMIN (`UserGroupMemberManageController.java:111-126`); домен-креатор = супер-админ нового домена | — | Олег (п.7) |

**Положительное (консенсус):** порядок вызовов `bootstrap()` корректен (FK соблюдены); diff-семантика вместо wipe+recreate — правильный выбор (steady-state = 0 DML, триггеры материализации не дергаются); `GrantKey`-dedup — разумная защита; удаление `GenerateMigrationForPermissions` (bootstrap = единственный писатель); UUID 15 новых permissions выверены по миграциям; DENY_ALL корректно исключён; insert-before-delete даёт безопасное направление отказа (избыток прав, не нехватка); изменение `@ProtectedBy` соответствует OR-семантике и политике TWINS-768; конвенция зарегистрирована в docs/README.md.

---

## Раунд 1 — Разведка (независимые позиции)

### Тимур «Индекс» (Data/DB)
**Позиция:** Approved с условиями → (Раунд 2, после предъявления P0-факта) **НЕ merge до фикса**.
**Факты:** unique index (user_group_id, permission_id) V1.4.170.03 покрывает SELECT по IN; 3 AFTER ROW триггера ведут `permission_mater_global` (grants_count ±1); удаление нулевых строк закомментировано (pre-existing, `permissions_get` фильтрует >0); у viewer'а нет footprint-записей (его триггеры — no-op); `@Transactional` нет → 2 транзакции; дедлоки маловероятны (детерминированный порядок вставок).
**Антипаттерны:** DML без индекса — нет; построчное удаление — есть, оправдано объёмом; тесты на DML-логику — отсутствуют.
**Ключевой вопрос:** полагается ли целевое окружение на MANAGE-гранты viewer'а из V1.4.267.01?

### Марина «Скальпель» (Critic / Red Team)
**Позиция:** **НЕ merge (блокер)** — «недоинвентаризированный SYSTEM_PERMISSIONS + delete-stale = гарантированный отзыв легитимных грантов на первом же рестарте. Это иронично ровно тем провалом, против которого PR направлен».
**Pre-mortem сценарии:** (1) 403 на 19 контроллерах после деплоя; (2) viewer теряет read-грант ATTACHMENT_RESTRICTION_VIEW + MANAGED-деградация; (3) «синдром исчезающего гранта» при SQL-хотфиксах (лог без перечня); (4) crash-loop при параллельном старте; (5) стабильный отказ старта при добавлении третьей группы без правки захардкоженного сета.
**Скрытые предположения:** «SYSTEM_PERMISSIONS полон» — ложно прямо сейчас; «грант отсутствующего в коде permission = мусор» — контрпример RESOURCE/STORAGE/ATTACHMENT_RESTRICTION; «VIEW_ONLY = `_VIEW`-суффикс» — молчаливый откат TWINS-930; «никто не кастомизирует системные группы».
**Условия merge:** +14 permissions; продуктовое решение viewer-MANAGE в JIRA; вывод сета из данных; catch(Exception)+транзакционность; guard-тест; лог ключей; преддеплойный аудит.

### Олег «Замок» (Security)
**Позиция:** GO с условиями → (Раунд 2, после P0-факта) **GO отозван: не merge до фикса**.
**Факты:** OR→одиночный action = сужение (fail-closed); runtime-API для `permission_grant_global` нет (TOCTOU исключён); окно на старте = супермножество прав (безопасная асимметрия), кэш TTL 1m; все 68 `_VIEW`-ключей в БД не гейтят мутаций (проверено); DENY_ALL — корректное исключение.
**Threat model:** изменение net security-positive (закрывает эскалацию MANAGE→мутации, лечит дрейф); угрозы — отсутствие аудита ревока, отсутствие CODEOWNERS, pre-existing USER_MANAGE→DOMAIN_ADMIN.
**Ошибка, снятая в Раунде 2:** утверждение «раннер глотает все исключения» — фактически ловится только `ServiceException`.

### Игорь «Телескоп» (Analyst)
**Позиция:** **НЕ merge сейчас — merge после фикса блокера.** «Ветка гарантированно отбирает у супер-админа три свежих фичи-раздела (TWINS-916/942/960) при первом же рестарте — прод-инцидент, который PR создаёт сам».
**Ключевой факт:** из 274 permission-id, когда-либо выданных системным группам миграциями, 14 не покрыты кодом (скриптовая сверка с учётом переименования id в V1.3.267.04).
**NFR/ATAM:** Maintainability + при условии теста-сверки; Scalability − умеренно (нет сериализации между инстансами, в отличие от Flyway того же приложения); Operability − (нет WARN при deletes, нет dry-run).
**Условия merge:** +14 permissions; catch(Throwable)+ON CONFLICT DO NOTHING; тест-инвариант + тест VIEW_ONLY; фиксация решения 930-vs-945; WARN-лог.

### Дмитрий «Бин» (Java/Spring)
**Позиция:** **НЕ merge.** BLOCKER №1 (14 permissions) + HIGH №2 (runner). Компиляция ветки — OK (spring-data-jpa 4.0.8, hibernate 7.2.25).
**Факты:** нигде в `bootstrap()` нет `@Transactional` (3 tx); `deleteAllById` — SELECT+DELETE на каждый id ([spring-data-jpa#3177](https://github.com/spring-projects/spring-data-jpa/issues/3177)); исключение из `ApplicationReadyEvent`-листенера роняет запуск; уточнение к ТЗ: bulk-delete `@Query`-метода на main не было (мёртвый import) — удаление не «заменили bulk на построчный»; i18n групп переиспользуют id миграций (upsert бьёт в те же строки); тестов на bootstrap 0 из 550 файлов.
**Главный антипаттерн ветки:** «код, способный удалять продакшен-гранты, без единого теста».
**Первоопричина P0:** доку «enum automatically grants» — три команды добавили enum+миграцию, поверив ей.

### Точки напряжения (выявлены Навигатором)
1. **Раскол вердиктов Раунда 1** (3×НЕ merge vs Approved/GO) — информационный, не оценочный: одобрившие проверяли живую локальную БД, отставшую от main на 3 миграции.
2. Escape-hatch `insert-only` (вопрос Дмитрия) — за/против.
3. `@Transactional` vs TransactionTemplate (self-invocation).
4. Exception vs Throwable в раннере.
5. Advisory lock: обязателен или follow-up.

---

## Раунд 2 — Столкновение

### Повестка
Снятие информационного раскола P0-фактом, верифицированным Навигатором (миграции в main vs SYSTEM_PERMISSIONS, `comm -23` по enum-константам); escape-hatch; механика транзакции; FactoryUsagesMode.

### Дискуссия (выжимка)
- **Навигатор** предъявляет верификацию P0 (14 грантов будут удалены на любом окружении с применёнными V1.4.364.03/391.01/402.01; локальная БД их не содержит — источник «безопасных» цифр Тимура/Олега).
- **Тимур:** «Мои "265 existing, 0 удалений" — артефакт отставшего стенда. По схеме: delete гранта → grants_count → 0 во всех footprint'ах → permissions_get скрывает. Меняю вердикт на НЕ merge».
- **Олег:** «GO отзываю: тихий revoke легитимных прав = A01-инцидент, создаваемый самим деплоем. Снимаю свою фактическую ошибку о catch — коллеги правы: ловится только ServiceException».
- **Escape-hatch:** Марина против («легализация дрейфа; предохранитель — тест-инвариант в CI + WARN с перечнем»), Олег присоединяется. Консенсус: без escape-hatch.
- **Транзакция:** Олег — «`@Transactional` на приватном методе при self-invocation не сработает (прокси), только TransactionTemplate»; Дмитрий принимает. Тимур: «не блокер — направление отказа безопасное (избыток прав)». Консенсус: follow-up через TransactionTemplate.
- **Exception vs Throwable:** консенсус `catch (Exception)` — DataIntegrityViolationException это RuntimeException; Errors (OOM/StackOverflow) глотать нельзя.
- **FactoryUsagesMode:** Марина усиливает Игоря — вернуть `{FACTORY_MANAGE, FACTORY_VIEW}` либо задокументировать исключение.

### Статус разногласий
- **Консенсус:** P0 = блокер (5/5 после снятия информационного раскола); тест-инвариант обязателен; WARN-лог обязателен; escape-hatch отвергнут; catch(Exception).
- **Раскол снят:** вердикты Тимура и Олега флипнуты фактом, не уговором.
- **Новые вопросы:** advisory lock (зависит от топологии деплоя), 930-vs-945 (продукт).

---

## Раунд 3 — Углубление

### Фокус
Границы pre-merge vs follow-up; advisory lock; продуктовые решения.

### Дискуссия (выжимка)
- **Advisory lock:** Игорь — «Flyway в этом же приложении сериализуется advisory-lock'ом; bootstrap — нет; с catch(Exception) гонка деградирует из "упавший под" в "error в логе, долечит рестарт"». Консенсус: в этой ветке catch(Exception) достаточно; advisory lock — follow-up, обязательный при подтверждённом rolling-старте 2+ узлов.
- **930-vs-945:** панель единогласно — решение владельца TWINS-930, не техническое; техническая рекомендация — строгий view-only (конвенция: MANAGE view-only-профилю не положен), с записью в JIRA/PR «TWINS-945 отменяет viewer-MANAGE TWINS-930» и предупреждением FE (viewer теряет TransitionMode.MANAGED, FactoryUsages, SQL-экспорты).
- **Breaking change для кастомных MANAGE-only групп:** не блокер мержа, блокер деплоя — pre-deploy SQL-аудит + release note.

### Статус
Согласованы границы: B1–B3 (блокеры мержа), C1–C4 (до мержа, дёшево), F1+ (follow-up тикеты). Открытыми остаются только продуктовые вопросы (930, FactoryUsagesMode) и топология деплоя.

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались (ни один не «пропал»)
- [x] Марина нашла контраргументы: P0-инвентаризация, отвергнутый escape-hatch, hardcode сета, скрытое допущение «список полон»
- [x] Антипаттерны проверены каждым по своему чеклисту (14 позиций в таблице)
- [x] Рекомендации конкретные: файлы, строки, методы, миграции, аннотации
- [x] Риски с mitigation (таблица ниже)
- [x] Источники с URL: 17 (Марины 5, Игоря 3, Олега 4, Дмитрия 6; Тимур — код/схема, docs.spring.io недоступен из сети, честно помечено)
- [x] Разногласия документированы: раскол вердиктов Раунда 1 (снят верифицированным фактом), escape-hatch, Exception-vs-Throwable, @Transactional-механика

---

## Синтез

### Ключевые выводы
1. **Архитектура верная, инвентаризация подвела.** Bootstrap-as-reconciliation с кодом как единственным источником правды — правильное решение многолетнего дрейфа миграций (панель 5/5); но список `SYSTEM_PERMISSIONS` неполон (минус 14), и delete-stale превращает это в прод-инцидент на первом же рестарте — иронично тот же класс отказа, против которого ветка направлена.
2. **Runner не держит контракт собственного javadoc.** Ловится только `ServiceException`; гонка параллельного старта (unique index) или сбой БД валят запуск.
3. **Код, удаляющий прод-гранты, не покрыт ни одним тестом**, и ничто структурно не связывает enum `Permissions` с `SYSTEM_PERMISSIONS` — дрейф случался 3+ раза и повторится без инварианта в CI.

### Рекомендации (по приоритету)

| # | Действие | Приоритет | Обоснование | Поддержка |
|---|----------|-----------|-------------|-----------|
| B1 | Добавить 14 `SystemPermission` в `SYSTEM_PERMISSIONS`: секции 0061 ATTACHMENT_RESTRICTION (5), 0062 RESOURCE (5), 0063 STORAGE (4); константы `SystemIds.Permission.*` уже есть; i18n name/desc — следующая свободная пара после 0012-…1269 | **Блокер мержа** | Иначе первый рестарт после деплоя отзывает 14 грантов DOMAIN_ADMIN → 403 на Resource/Storage/AttachmentRestriction API | 5/5 |
| B2 | `SystemEntityBootstrapRunner`: `catch (ServiceException)` → `catch (Exception)` + log.error со стеком | **Блокер мержа** | Контракт javadoc; гонка старта; JVM не должна падать от bootstrap | 5/5 |
| B3 | Тест-инвариант: каждая константа `Permissions` глобальной группы присутствует в `SYSTEM_PERMISSIONS` по id (поймал бы B1 автоматически) + unit `isGrantedByRule` (суффикс, extras, DENY_ALL) и reconcile-diff на фикстурах | **Блокер мержа** | Дрейф 3+ раза; ноль тестов сейчас | 5/5 |
| C1 | Выводить `ALL_SYSTEM_USER_GROUPS_SET` из `SYSTEM_USER_GROUPS` (stream-toSet) вместо хардкода | До мержа | Рассинхрон = стабильный отказ старта со 2-го рестарта | Марина |
| C2 | WARN-лог отзываемых ключей `(userGroupId, permissionId)` при ненулевых deletes (не только агрегат INFO) | До мержа | Silent revocation — находка для аудита | Олег, Дмитрий, Марина, Игорь |
| C3 | Поправить `permission_convention.md`: грант даёт запись в `SYSTEM_PERMISSIONS`, а не enum; javadoc grant-рула привести к реализации | До мержа | Неверная формулировка — первопричина B1 | Дмитрий, Марина |
| C4 | Зафиксировать решение 930-vs-945 в JIRA/PR-описании + release note; предупредить FE о потере viewer'ом MANAGED-режимов | До мержа | Молчаливый откат продукт-решения | Марина, Игорь, Тимур, Олег |
| F1 | Advisory lock (`pg_try_advisory_xact_lock`) вокруг реконсиляции или `INSERT … ON CONFLICT DO NOTHING` | Follow-up; обязателен при подтверждённом параллельном старте | Flyway того же приложения сериализуется — bootstrap нет | Игорь, Тимур, Дмитрий |
| F2 | Атомарность реконсиляции через `TransactionTemplate` (не `@Transactional` — self-invocation) | Follow-up | Крах между tx оставляет частичное состояние (долечивается рестартом) | Дмитрий, Олег, Марина |
| F3 | `deleteAllByIdInBatch` / derived bulk delete | Follow-up | O(1) statement'ов вместо N×(SELECT+DELETE) | Дмитрий |
| F4 | i18n: заполнять name/key и usageCounter при merge; осиротевшие i18n миграций — конвенция или подчистка | Follow-up | Merge затирает name=null, usage_counter=0 (преемственный паттерн) | Дмитрий, Марина |
| F5 | Testcontainers-интеграционный тест реконсиляции (мигрированная БД + дрейф → рестарт → ожидаемый набор) | Follow-up | Регрессоопасная зона | Дмитрий, Олег |
| F6 | `.github/CODEOWNERS` на `bootstrap/**`, `service/permission/**`, `enums/consts/SystemIds.java` + пункт конвенции о security-review | Follow-up (процесс) | Один слитый PR расширяет супер-админов всех доменов | Олег |
| F7 | `FactoryUsagesMode`: вернуть `{FACTORY_MANAGE, FACTORY_VIEW}` либо задокументировать осознанное исключение | Follow-up (продукт) | Read-режим под action-permission противоречит конвенции | Игорь, Марина |
| F8 | Pre-deploy SQL-аудит кастомных групп с MANAGE-only по 5 снятым парам + аудит грантов системных групп; release notes; smoke viewer-профиля после первого старта | **Блокер деплоя** (не мержа) | Breaking change без миграционного пути | Марина, Игорь, Олег |
| F9 | Бэклог: отдельный permission на управление членством в системных группах (сейчас `USER_MANAGE` вводит в DOMAIN_ADMIN) | Бэклог | Pre-existing эскалация | Олег |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Первый рестарт отзывает 14 грантов → 403 на 3 разделах API | Определённая (без B1) | Прод-инцидент P1 | B1 + B3 | Разработка |
| Гонка параллельного старта → unique violation → падение пода | Низкая-средняя (зависит от топологии) | Crash-loop нового пода | B2 (минимум), F1 | DevOps: подтвердить топологию |
| Viewer теряет MANAGED-режимы → FE-деградация viewer-профиля | Определённая (по дизайну) | UX/поддержка | C4 + smoke + решение владельца TWINS-930 | Продукт |
| Кастомные MANAGE-only группы/сервис-аккаунты теряют 14 эндпоинтов | Неизвестная (без аудита) | 403 у заказчиков | F8 pre-deploy аудит | Ops |
| Ручные SQL-хотфикс грантов системным группам исчезают при рестарте | Средняя | «Синдром исчезающего гранта» | C2 WARN + конвенция | Ops |

### Инсайты
1. **Первоопричина блокера — одна строка документации.** Формулировка «добавление в enum автоматически грантует» (вместо «запись в SYSTEM_PERMISSIONS») — три свежие фичи (TWINS-916/942/960) добавили enum+миграцию, поверив ей. Доку чинить вместе с кодом (C3).
2. **Метод ревью имеет значение.** Трое нашли один и тот же блокер тремя разными методами (сверка enum↔список, разбор миграций, скриптовая сверка id); двое, проверявшие живую локальную БД, пропустили его — стенд отстал от main на 3 миграции. Ревью источников правды должно идти по всем каналам записи (код + миграции), а не по снимку одной БД.
3. **PR сам отзывает permission, которым сам же гейтит** (ResourceDeleteController → RESOURCE_DELETE) — самопересечение, мгновенный детектор.
4. **Пинг-понг viewer-политики:** TWINS-768 (строго view-only) → TWINS-930 (+section MANAGE) → TWINS-945 (снова строго) — третья смена за год, ни одна не зафиксирована как явное продуктовое решение.
5. **0 тестов на код, удаляющий прод-гранты** — главный структурный антипаттерн ветки; инвариант в CI (B3) делает класс дрейфа структурно невозможным.

### Нерешённые разногласия
- **930-vs-945 (viewer section-MANAGE):** техническая рекомендация панели — строгий view-only, но решение за владельцем TWINS-930; альтернатива — расширить `VIEW_ONLY_EXTRA_PERMISSION_KEYS`.
- **FactoryUsagesMode под FACTORY_UPDATE:** исключение осознанно (usages — тех.инфо редактирующего) или вернуть пару `{FACTORY_MANAGE, FACTORY_VIEW}` — за владельцем раздела.
- **Топология деплоя (параллельный старт 2+ узлов):** неизвестна панели; от неё зависит обязательность F1.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** НЕ merge. Направление правильное, но PR в текущем виде сам создаёт P0-инцидент недоинвентаризацией. После B1–B3 + C1/C2 — merge; escape-hatch не вводить.
- **Игорь «Телескоп»:** НЕ merge до фикса блокера; после B1–B3 + фиксации 930-решения — merge. Архитектура закрывает многолетнюю боль дрейфа; подкрепить инвариантом в CI.
- **Дмитрий «Бин»:** НЕ merge: один BLOCKER + один HIGH. B1–B3 обязательны; пункты 3–5 — follow-up; i18n/дока — косметика, но доку поправить сразу (первопричина).
- **Олег «Замок»:** GO отозван до B1–B2; по сути изменение net security-positive (закрывает эскалацию MANAGE→мутации, добавляет tamper-recovery). Условия: перечневый WARN-аудит, CODEOWNERS, pre-deploy аудит.
- **Тимур «Индекс»:** НЕ merge до фикса (вердикт обновлён после P0-факта). Схема/триггеры выдерживают дифф; catch(Exception) — блокер; advisory lock при rolling-деплое.

---

## Источники

1. pythonspeed.com — Decoupling DB migrations from server startup — https://pythonspeed.com/articles/schema-migrations-server-startup (Марина)
2. JetBrains — Database Migrations in the Real World — https://blog.jetbrains.com/idea/2025/02/database-migrations-in-the-real-world (Марина)
3. tayjava — Run migrations on the pipeline step — https://tayjava.com/technologies/run-database-migrations-on-the-pipeline-step-order-and-risks (Марина)
4. Stack Overflow — Seeding via Flyway — https://stackoverflow.com/questions/54812890/is-seeding-data-using-database-migration-tools-like-flyway-a-good-practice (Марина)
5. Reddit r/dotnet — Seeding at startup — https://www.reddit.com/r/dotnet/comments/1iyphma/database_seeding_in_the_application_startup_migrations (Марина)
6. Running Flyway Safely in Multi-Replica K8s — https://rurutia1027.medium.com/avoid-migration-chaos-spring-boot-flyway-with-multi-replica-pods-in-kubernetes-c04596ea98ad (Игорь)
7. Flyway in production: five failure patterns — https://perun.au/insights/flyway-production (Игорь)
8. Techniques for Idempotency in seeds — https://dev.to/bytonsalty/techniques-for-idempotency-in-seedsexs-591l (Игорь)
9. OWASP A01:2021 Broken Access Control — https://top10.owasp.org/2021/A01_2021-Broken_Access_Control (Олег)
10. OWASP A01:2025 — https://top10.owasp.org/2025/A01_2025-Broken_Access_Control (Олег)
11. CodeAnt A01 rules — https://docs.codeant.ai/application_rules/a01-broken-access-control (Олег)
12. Privilege escalation через bootstrap-флоу — https://medium.com/@vashuvats/the-admin-door-that-never-closes-privilege-escalation-in-a-boats-server-591fbc1c59db (Олег)
13. spring-data-jpa#3177 (deleteAllBy N+1) — https://github.com/spring-projects/spring-data-jpa/issues/3177 (Дмитрий)
14. SO — deleteAllBy makes more DELETE queries — https://stackoverflow.com/questions/77556669/how-does-deleteallby-method-work-in-spring-data-jpa-why-does-it-it-make-more (Дмитрий)
15. deleteAllInBatch explained — https://javabulletin.substack.com/p/spring-data-jpa-deleteallinbatch (Дмитрий)
16. SO — how to prevent Spring Boot app from starting — https://stackoverflow.com/questions/76153687/how-to-prevent-spring-boot-app-from-starting (Дмитрий)
17. spring-boot#22776 / #22100 — exceptions from listeners — https://github.com/spring-projects/spring-boot/issues/22776, https://github.com/spring-projects/spring-data-jpa/issues/3177 (Дмитрий)

*Протокол сгенерирован навыком «Экспертная панель» (5 экспертов, 3 раунда + верификация Навигатора).*

---

## Постскриптум: блокеры применены (2026-12-10, сразу после панели)

- **B1 ✓** — в `SYSTEM_PERMISSIONS` добавлены 14 записей: секции 0061 ATTACHMENT RESTRICTION (5), 0062 RESOURCE (5), 0063 STORAGE (4); i18n `0012-00000000126a…1285` (следующий свободный блок после 124c–1269). Идентификаторы сверены с миграциями V1.4.364.03/391.01/402.01 — реконсиляция перестаёт считать эти гранты stale.
- **B2 ✓** — `SystemEntityBootstrapRunner` ловит `Exception` (было `ServiceException`) с комментарием-обоснованием; неиспользованный импорт убран. Javadoc «Catches all exceptions» теперь соответствует коду.
- **B3 ✓** — новый `core/src/test/java/org/twins/bootstrap/SystemEntityBootstrapDataTest.java` (5 тестов, зелёные): enum↔SYSTEM_PERMISSIONS в обе стороны (поймал бы P0 до фикса), уникальность id/key/i18n, VIEW_ONLY допускает только read-scope и никогда `*_MANAGE`, ALL_PERMISSIONS всё кроме deny-маркера, `ALL_SYSTEM_USER_GROUPS_SET` зеркалит `SYSTEM_USER_GROUPS`. Для тестируемости `isGrantedByRule` стал `static` package-private (тело без изменений).

Примечание к прогону: `:twins-core:compileTestJava` падает на **main** (не связано с веткой) — тесты `WidgetAccessor*Test`/`DataGrabberTest` (TWINS-814) ссылаются на классы, удалённые TWINS-961 (`f4d861d8f`); для прогона они временно выносились из дерева и возвращены. Нужен отдельный фикс на main.

Не применены (вне запроса): C1–C4, F1+. Панельные вердикты после B1–B3: merge возможен; перед деплоем — F8 (SQL-аудит + release notes) и решение 930-vs-945.
