# Протокол экспертной панели — review ветки TWINS-913

**Дата:** 2026-09-02
**Задача:** Review ветки TWINS-913 (relation twin в TwinLink операциях) перед merge в main
**Тип:** Код-ревью
**Вердикт панели:** **MERGE С УСЛОВИЯМИ** — блокеры **B2/B3/B4 исправлены 2026-09-03**; **B1 переклассифицирован владельцем** (перенос миграции backlog→migration при релизе — установленный процесс команды, не блокер); до merge остаётся **B5** (минимальный интеграционный тест).

**Объём ветки:** 8 коммитов, 51 файл, +1561/−156. Миграция `V1.4.359.01__TWINS-relation_twin_class.sql` — untracked, вне коммитов.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (верификация фактов, карта разногласий)
- **Марина «Скальпель»** — критик / Devil's Advocate (pre-mortem, скрытые предположения)
- **Игорь «Телескоп»** — системный аналитик (dependency map, ATAM, tech debt)

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring enterprise — *подключён: сервис-слой, транзакции, JPA, N+1, тесты (запущены лично, JDK 21)*
- **Тимур «Индекс»** — DBA/PostgreSQL — *подключён: миграция, триггер/FK/CHECK, Flyway-процесс*
- **Олег «Замок»** — security-архитектор — *подключён: permission-модель, mass assignment, domain isolation*

Раунд 1 — 5 независимых субагентов параллельно (изоляция мнений). Раунды 2–3 — общая дискуссия.

---

## Research base (ключевые источники)

| Тема | Источник |
|---|---|
| save/preset-id → merge, SELECT-before-INSERT | [Spring Data JPA docs](https://docs.spring.io/spring-data/jpa/reference/jpa/entity-persistence.html), [Baeldung](https://www.baeldung.com/spring-data-jpa-skip-select-insert), [Mihalcea](https://vladmihalcea.com/jpa-persist-merge-hibernate-save-update-saveorupdate/), [Janssen](https://thorben-janssen.com/persist-save-merge-saveorupdate-whats-difference-one-use/) |
| Batch inserts | [Baeldung](https://www.baeldung.com/jpa-hibernate-batch-insert-update), [dev.to](https://dev.to/amrutprabhu/spring-boot-jpa-bulk-insert-performance-by-100-times-fn4) |
| @Transactional rollbackFor | [Spring docs](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/rolling-back.html) |
| Shared PK / one-to-one | [Baeldung](https://www.baeldung.com/jpa-one-to-one), [stackfull](https://stackfull.github.io/blog/2016/08/29/jpa-onetoone-with-shared-primary-key.html), [Hibernate forum](https://discourse.hibernate.org/t/mapping-unidirectional-one-to-one-relations-correctly/10109), [SO](https://stackoverflow.com/questions/63990708/postgresql-one-to-one-which-approach-is-better), [Gajus](https://gajus.com/blog/designing-one-to-one-relationships-in-postgresql) |
| Trigger vs app-логика | [SE Exchange](https://softwareengineering.stackexchange.com/questions/460790/when-does-it-make-sense-to-use-database-triggers-for-data-normalization), [Ask TOM](https://asktom.oracle.com/ords/f?p=100:11:0::::P11_QUESTION_ID:2143974700346554115) |
| Каскады/триггеры PG | [Kevin Locke](https://kevinlocke.name/bits/2013/02/12/postgresql-cascading-delete-trigger-visibility/), [PG docs DDL Constraints](https://www.postgresql.org/docs/current/ddl-constraints.html) (DEFERRABLE, NULL проходит CHECK) |
| Zero-downtime миграции | [Spring.io](https://www.spring.io/blog/2016/05/31/zero-downtime-deployment-with-a-database), [Redgate/Flyway](https://www.red-gate.com/hub/product-learning/flyway/shared-database-blue-green-deployments/), [PlanetScale](https://planetscale.com/blog/backward-compatible-databases-changes), [Fowler ParallelChange](https://martinfowler.com/bliki/ParallelChange.html) |
| Security | [OWASP API6 Mass Assignment](https://owasp.org/API-Security/editions/2019/en/0xa6-mass-assignment/), [Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Mass_Assignment_Cheat_Sheet.html), [OWASP API5:2023 BFLA](https://owasp.org/API-Security/editions/2023/en/0x11-t10/), [BOLA](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/), [LoginRadius multi-tenant](https://www.loginradius.com/blog/identity/what-is-multi-tenant-authorization) |
| Pre-mortem | [Gary Klein](https://www.gary-klein.com/premortem), [PayPal Tech](https://medium.com/paypal-tech/pre-mortem-technically-working-backwards-1724eafbba02) |

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель»
**Позиция:** MERGE С УСЛОВИЯМИ (без миграции — НЕ МЕРДЖИТЬ).
**Ключевое:** pre-mortem выявил три сценария падения прода: (1) merge as-is → main падает на первом SELECT'е Link/TwinLink (нет колонок); (2) админ включает relation-класс → массовые отказы в создании линков из-за `fillOwner`/`loadTwinflow`/`checkTwinClassQuota` полного twin-pipeline; (3) «куда делись мои связи» — юзер удаляет непонятный relation twin через twin-API → FK CASCADE молча убивает twin_link без history/permission.
Подтвердила steel-man'ом: flush-порядок twins→twin_links реален (`TwinChangesService.applyChanges:78`), ловушки preset-id merge и relink-reuse закрыты, фикс pre-existing бага `get(1)`→`getFirst()` ценен.

### Игорь «Телескоп»
**Позиция:** MERGE С УСЛОВИЯМИ.
**Ключевое:** dependency map — фича корректно доезжает до search/sort/draft/history; gRPC/GraphQL резолверы получают её автоматически. 🔴 FieldTyperLink (`serializeValue:96-112`) создаёт линки **в обход** `createRelationTwins` — одна и та же линка имеет relation twin или нет в зависимости от пути создания. 🟡 Изолированная копия (`MultiplierIsolatedCopyWithDepth*`) теряет атрибуты — `wrapAll` с пустыми fields. Лучшее решение ветки: relation twin через полный twin-pipeline (не кастомная полусущность) и composition-доменные объекты.

### Дмитрий «Бин»
**Позиция:** MERGE С УСЛОВИЯМИ. **Запустил тесты лично (JDK 21): BUILD SUCCESSFUL** — `TwinLinkServiceRelationTwinTest` 8/8, `RelationTwinFieldsConverterTest` 5/5, маппер-тесты зелёные.
**Ключевое:** N+1-гигiena честная (`beforeCollectionConversion` гарантирует батч; старый `//todo fix N+1` в updateTwinLinks починен `findEntitiesSafe`). Ловушки 1/2/4 handoff закрыты кодом. 🟡 `TwinService.updateTwin` entry-points (`:925,929`) без `@Transactional` — неатомарность update-пути (pre-existing, фича расширяет окно). 🟡 pre-existing N+1 в `processAlreadyExisted` (`:175,186`). 🟡 `isEntityReadDenied=false` (todo) на TwinLinkService.

### Тимур «Индекс»
**Позиция:** MERGE С УСЛОВИЯМИ.
**Ключевое:** 🔴 **коллизия версий Flyway** — backlog `V1.4.359.01` vs активная `migration/V1.4.359.01__TWINS-912` — при переносе «как есть» Flyway упадёт. Триггер прошёл все три сценария каскадов (проверено по init-дампу: дети twin(id) все CASCADE, рекурсия невозможна — строго убывающий DAG по id). 🔴 нет индекса на `link.relation_twin_class_id` (нарушение CLAUDE.md и прецедента TWINS-665). 🟡 FK не DEFERRABLE — корректность INSERT держится только на порядке Hibernate ActionQueue. 🟡 CHECK пропускает NULL — главный реальный риск (trap #2) не ловится. 🟡 DESC-сортировка по relationTwinName поднимет NULL-строки первыми (PG NULLS FIRST).

### Олег «Замок»
**Позиция:** NO-GO в текущем виде → GO после правок.
**Ключевое:** 🔴 **обход create-permission**: `TwinCreate.checkCreatePermission=false` по умолчанию, `relationTwinCreates` флаг не ставит — держатель LINK_CREATE создаёт twin'ы класса с чужим `createPermissionId`, **наполняя их собственными значениями** (прецедент job_twin неприменим — там нет пользовательского ввода). 🔴 **обход EDIT-permission** на обоих update-путях (`checkEditPermission=false`). 🟢 mass assignment закрыт schema-allowlist'ом (`mapFields` резолвит против схемы + field-level editPermission enforced); домен relation twin держится транзитивно (домен класса линка). 🟡 read-denied relation twin валит листинг throw'ем вместо filter-and-skip; 🟡 NPE на system-классе (`LinkService.java:93` — `getDomainId().equals` без null-guard); 🟡 триггер удаляет twin без audit-записи.

### Точки напряжения (карта Навигатора)
1. Permission-флаги: блокер (Олег) vs «осознанный trade-off» (Марина, waiver по прецеденту job_twin)
2. Интеграционный тест: gate merge (Дмитрий) vs gate release (Марина, Игорь)
3. Противоречие по domain isolation (Дмитрий vs Олег) — разведено: разные плоскости
4. DEFERRABLE FK (Тимур) vs код-гарантия flush-порядка (Дмитрий/Марина подтвердили порядок)
5. FieldTyperLink: чинить или документировать (Игорь — единственный, кто нашёл)

---

## Раунд 2 — Столкновение

**Permission-waiver.** Марина steel-man'ила waiver (тень линка, прецедент job_twin), Олег разобрал прецедент по строкам: job twin не несёт пользовательских полей, relation twin несёт `relationTwinFields` из body → OWASP API6/API5. Игорь усилил: нельзя пользоваться благами «обычный twin» (полный pipeline) и отказываться от его permission-модели. Дмитрий: фикс — 3 строки, семантика безопасна (чек срабатывает только если админ явно назначил классу createPermissionId). **Марина сменила позицию: waiver снят, блокер.**

**Timing теста.** Дмитрий: тест — про DB-контракт ветки, ни один SQL миграции не исполнялся автоматикой; Testcontainers поймал бы и коллизию версий. Марина уточнила позицию: **минимальный** тест (create/CHECK/delete/relink) — до merge (~1.5 ч, инфраструктура готова), **полный** end-to-end — до релиза. Консенсус 5/5.

**Domain isolation.** Противоречие разведено: Олег говорил про домен relation twin (держится: домен класса линка, `LinkService.validateEntity:89-94`), Дмитрий — про `isEntityReadDenied=false` todo на самой twin_link (pre-existing). Итог: не блокер ветки, follow-up.

**DEFERRABLE.** Тимур: порядок flush — контракт, живущий в java-комментарии, а не в схеме; `DEFERRABLE INITIALLY DEFERRED` — одна строка. Дмитрий снял возражение: подтверждал порядок, не возводя в контракт; меры параллельны, не альтернативны.

**FieldTyperLink.** Игорь: через field-путь нельзя передать relationTwinFields → «настоящий» фикс = расширение API. Марина: фича не выкачена, включённых классов нет → fail-fast сейчас ничего не ломает и стоит полчаса. Решение: fail-fast + follow-up на полную поддержку.

**Вердикт.** Олег конвертировал NO-GO → GO после правок (оба его блокера закрываемы в ветке).

## Раунд 3 — Спецификация правок

Панель детализировала точечные изменения (см. «Рекомендации»). Спорных решений не осталось; распределение follow-up'ов — в таблице рисков. Один процессный вопрос оставлен владельцу процесса (не коду): как миграция оказалась untracked после 8 коммитов «зелёного» состояния — дыра в определении done или осознанный workflow backlog.

---

## Найденные проблемы в коде (сводка)

### 🔴 Блокеры merge

| # | Проблема | Локация | Суть |
|---|---|---|---|
| ~~B1~~ 🟢 | ~~Миграция вне коммитов + коллизия версии + backlog~~ — **переклассифицировано 2026-09-03 владельцем: НЕ блокер** | `db/migration_backlog/V1.4.359.01__TWINS-relation_twin_class.sql` (untracked) | Перенос backlog→migration при релизе — установленный процесс команды. При переносе выбрать свободный номер версии (плейсхолдер `V1.4.359.01` коллидирует с TWINS-912 в `migration/`) и реальный тикет |
| B2 ✅ | Обход create/edit permission — **исправлено 2026-09-03** | `TwinLinkService.java:280,305,341` | `setCheckCreatePermission(true)` в `relationTwinCreates`; `setCheckEditPermission(true)` в `relationTwinUpdates` и `updateTwinLinks`. Тесты 21/21 зелёные |
| B3 ✅ | Нет индекса на FK — **исправлено 2026-09-03** | миграция, после колонки | `CREATE INDEX IF NOT EXISTS idx_link_relation_twin_class_id ON link (relation_twin_class_id)` добавлен |
| B4 ✅ | FieldTyperLink — молчаливая асимметрия — **исправлено 2026-09-03; 2026-09-04 SUPERSeded полной унификацией**: fail-fast снят, `serializeValue` сведён к `TwinLinkService.reconcileLinks` (state-based дифф → TwinLinkCUD → cudTwinLinks) — поле создаёт пустые AUTO relation twins, reuse на релинке, MANDATORY-гард; см. handoff #15 | `FieldTyperLink.java:91-97` (`serializeValue`) | Fail-fast `TWIN_LINK_INCORRECT` при `relationTwinClassId != null` и непустом значении поля (pure-delete с пустым значением разрешён — триггер чистит relation twin) + 2 юнит-теста |
| B5 | DB-lifecycle не исполнен ни разу автоматикой | нет теста | Триггер/CHECK/FK CASCADE/relink-reuse проверены только моками; Flyway-применение миграции (и коллизия версий) не проверяется CI |

### 🟡 Существенные (follow-up, приоритезированы ниже)

| # | Проблема | Локация | Комментарий |
|---|---|---|---|
| F1 | `updateTwin` entry-points без `@Transactional` | `TwinService.java:925,929` | Неатомарность: `saveAllAndLog` линков (:366) + отложенные field-апдейты relation twin; pre-existing, фича расширяет окно |
| F2 | `isEntityReadDenied=false` (todo) | `TwinLinkService.java:91-94` | Domain-check twin_link отсутствует (pre-existing); фича расширяет поверхность записи |
| F3 | Relation twin ≠ endpoint — не enforced | дизайн | Линк на relation twin / удаление через twin-API → молчаливые каскады в обход permission/history |
| F4 | Триггер удаляет twin без audit | миграция `:25-38` | `linkDeleted` history есть, `twinDeleted` для relation twin — нет; invalidate()/recompute тоже мимо |
| F5 | NPE на system-классе | `LinkService.java:93` | `getRelationTwinClass().getDomainId().equals(...)` без null-guard (domainId=null у системных) |
| F6 | Read-denied relation twin валит листинг throw'ем | `TwinLinkRestDTOMapper.java:66-69` + `findEntitiesSafe(ifDeniedThrows)` | Паттерн платформы для нечитаемых twin'ов — filter-and-skip (`TwinLinkService.java:443-444`) |
| F7 | Изолированная копия теряет атрибуты линков | `MultiplierIsolatedCopyWithDepth*:190,276` | `wrapAll` с пустыми fields → пустой/sketch relation twin в копии |
| F8 | Late-enabled класс: нет backfill | дизайн | Старые линки не получают relation twin; fail-fast только при передаче полей |
| F9 | CHECK пропускает NULL (trap #2 не ловится) | миграция `:18-19` + код | Инвариант «класс задан ⇔ twin существует» в DB не выражен; прикрыт app-кодом + тестом |
| F10 | Preset-id save → SELECT-before-INSERT на каждый relation twin | `relationTwinCreates` → `saveAllAndFlush` | Платформенный паттерн (как job_twin); лечение — `Persistable.isNew()` (глобально, осторожно) |
| F11 | Pre-existing N+1 в `processAlreadyExisted` | `TwinLinkService.java:175,186` | per-link запросы; лечится одним IN-запросом |
| F12 | Неизвестные ключи relationTwinFields молча дропаются | `TwinFieldValueRestDTOReverseMapperV2.java:59-62` | fail-open на опечатку (паритет с twin-полями, но для нового API лучше throw) |
| F13 | Race параллельных addLinks на uniq-link | нет unique index на `(src_twin_id, link_id)` | Дубликат → «Multiple links not valid» навсегда; pre-existing, фича амплифицирует |
| F14 | Смена семантики API: skip → throw на плохих id | `updateTwinLinks` (`findEntitiesSafe`) | Осознанно (handoff trap 4), но видно клиентам — changelog |

---

## Рекомендации

### До merge (блокеры)

| # | Действие | Детали | Трудоёмкость |
|---|---|---|---|
| 1 | Перенести и закоммитить миграцию | `migration_backlog/` → `db/migration/`, версия **≠ 1.4.359.01** (коллизия с TWINS-912), напр. `V1.4.360.01__TWINS-913_relation_twin_class.sql`; реальный тикет в имени | 15 мин |
| 2 | Дополнить миграцию | (а) `CREATE INDEX IF NOT EXISTS idx_link_relation_twin_class_id ON link(relation_twin_class_id);` (б) CHECK идемпотентно через `DO $$ ... IF NOT EXISTS (SELECT FROM pg_constraint ...) ... $$`; (в) `WHEN (OLD.relation_twin_id IS NOT NULL)` на триггер; (г) FK → `DEFERRABLE INITIALLY DEFERRED`; (д) rollback-план комментарием (drop trigger → delete relation twins → drop FK/CHECK/колонки) | 30 мин |
| 3 | Permission-флаги | `setCheckCreatePermission(true)` в `relationTwinCreates`; `setCheckEditPermission(true)` в `relationTwinUpdates` и в relation-twin-ветке `updateTwinLinks` | 15 мин |
| 4 | FieldTyperLink fail-fast | В `serializeValue` после `prepareTwinLinks`: если `link.getRelationTwinClassId() != null` → `ServiceException` «use links[] API» | 30 мин |
| 5 | Минимальный интеграционный тест (Testcontainers) | Flyway apply (ловит коллизию версий) → create link: relation twin создан, ID equality, CHECK ок → delete twin_link: триггер удалил relation twin → relink: reuse, `relationTwinId` не занулён. Полный end-to-end (каскады в обе стороны, relink-матрица) — до релиза | 1.5 ч |
| 6 | Решить судьбу `gradle.properties` | `-Xmx4g` staged — закоммитить вместе с веткой (иначе OOM у остальных) | 1 мин |

### После merge (follow-up, до релиза или отдельными тикетами)

F1 `@Transactional` на `TwinService.updateTwin` entry-points · F3+F4 guard «relation twin ≠ endpoint» + audit-запись · F5 null-guard · F6 filter-and-skip · F7 атрибуты при isolated copy · F8 backfill-инструмент · F9 интеграционный тест на NULL-пробой · F10 `Persistable.isNew()` · F11 батч в `processAlreadyExisted` · F12 fail-closed ключи · F13 partial unique index `(src_twin_id, link_id)` для uniq-типов · полный end-to-end тест · ADR (страница): почему ID equality + DB-lifecycle, отличие от job_twin, relink=REUSE · changelog по F14 · продуктовое решение по hardcoded имени `"relation twin"` (`TwinLinkService.java:296`).

---

## Quality Gates ✓

- [x] Все эксперты высказались (5/5 в Раунде 1, все — в Раундах 2–3)
- [x] Марина нашла контраргументы: steel-man waiver → смена позиции под аргументом; pre-mortem п.2 (квоты/twinflow)
- [x] Антипаттерны проверены каждым по своему чеклисту (найдено: 5 🔴 + 14 🟡)
- [x] Рекомендации конкретные: файлы, строки, SQL-конструкции
- [x] Риски с mitigation (таблицы выше)
- [x] Источники с URL: 30+ (список в research base)
- [x] Разногласия документированы (5 точек напряжения, 4 закрыты в Раунде 2, 1 процессный — оставлен владельцу)

## Синтез

### Ключевые выводы
1. **Ядро реализации добротное** — relink-логика (ловушки preset-id merge и null-wiring закрыты), N+1-гигиена, composition-доменные объекты, полный twin-pipeline для shadow-сущности, починенный pre-existing баг `get(1)` и старый N+1 в `updateTwinLinks`. Тесты зелёные (запущены лично).
2. **Ветка в текущем виде физически нерабоча на main** — незакоммиченная миграция при закоммиченном JPA (гарантированный `column does not exist`), плюс коллизия версий Flyway с TWINS-912.
3. **Дыра в permission-модели** — LINK_CREATE позволяет создавать и наполнять twin'ы класса с чужим createPermission; прецедент job_twin неприменим (нет пользовательского ввода). Фикс — 3 строки.
4. **DB-контракт не проверен ни разу автоматикой** — триггер/CHECK/FK исполнялись только в голове автора; минимальный Testcontainers-тест обязателен до merge.
5. Конструкция CHECK+FK+trigger корректна по существу (каскады сходятся, рекурсия невозможна — убывающий DAG по id, дети twin(id) чистятся — проверено по init-дампу).

### Инсайты
- Дискуссия «тень линка vs полноценный twin» разрешается признаком *пользовательский ввод*: как только shadow-сущность несёт данные из body, permission-модель обязана считать её сущностью.
- Порядок flush Hibernate — контракт, живущий в java-комментарии; инварианты, от которых зависит целостность, должны жить в схеме (DEFERRABLE) или тесте.
- Backlog-процесс миграций имеет скрытую ловушку: версия-плейсхолдер коллидирует с параллельными ветками — нужен автоматический checkout свободной версии при переносе backlog→migration.

### Нерешённые разногласия
- Нет технических. Процессный вопрос (кто владеет переносом миграций backlog→migration и почему «зелёное» состояние не включает схему) — владельцу процесса.

## Финальные позиции экспертов

- **Марина «Скальпель»:** MERGE С УСЛОВИЯМИ. Ядро добротное, но без миграции в коммитах merge — это гарантированный простой main, а не риск. После правок — за.
- **Игорь «Телескоп»:** MERGE С УСЛОВИЯМИ. Архитектура выдерживает системный разбор; главное условие — закрыть молчаливые асимметрии (FieldTyperLink) и подтвердить DB-ставку тестом. ADR — обязательно.
- **Дмитрий «Бин»:** MERGE С УСЛОВИЯМИ. К ядру претензий нет — лучше, чем было на main; тесты зелёные. Блокеры — процедурные (миграция) и три строки permission-флагов.
- **Тимур «Индекс»:** MERGE С УСЛОВИЯМИ. Схема корректна, но миграция обязана ехать с новой версией, индексом, DEFERRABLE и идемпотентным CHECK в одном PR с кодом.
- **Олег «Замок»:** GO после правок. Permission-флаги — не догма security, а три строки; waiver не подписываю, потому что relation twin несёт пользовательские данные. Остальное — жёлтый follow-up с владельцами.

---

*Протокол сгенерирован навыком «Экспертная панель»*
