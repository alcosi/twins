# PR 1054 (TWINS-879) — Expert Panel Review

**Дата:** 2026-07-17
**PR:** [alcosi/twins#1054](https://github.com/alcosi/twins/pull/1054) — *TWINS-879: introduce data fix, validation, and usage counters for twin_factory_condition_set integrity*
**Автор:** VasiliZas · Ветка: `TWINS-879-factory-add-condition-set-protection-triggers` → `main`
**Состав изменений:** 4 SQL-миграции в `db/migration_backlog/`, +816 строк (только SQL, без Java)

---

## Вердикт (up front)

> ### ⚠️ Мёрджить В BACKLOG — можно (runtime-эффект нулевой). Продвигать в `db/migration/` и деплоить — ТОЛЬКО после отработки гейтов ниже.
>
> **Условный Approve (4/5 панели).** Марина «Скальпель» голосовала за BLOCK — её позиции учтены как обязательные pre-deploy гейты, но severity понижен: ключевое обстоятельство — миграции лежат в `migration_backlog/`, который Flyway **не исполняет**, поэтому сам по себе мёрж ничего не запускает.

**Краткая причина:** PR закрывает реальную дыру целостности (FK + триггеры для инварианта «один condition_set → одна factory») и логика data-fix зеркальна уже существующей app-семантике клонирования. Но реализация содержит: (1) нарушения конвенции idempotency, (2) correctness-баг race-condition на главной ответственности триггера, (3) зависимость инварианта от денормализованных счётчиков без reconciliation, (4) непокрытый тестом риск в clone-factory. Всё это чинится ~1 днём работы; ни один пункт не требует переделки архитектуры.

---

## Ключевой контекст (меняет решение о мёрдже)

1. **`migration_backlog/` не исполняется Flyway.** Проверено: `spring.flyway.locations` не переопределён → дефолт `classpath:db/migration`. Кроме того, Flyway отключён в localhost/onsdev2/onstest (`spring.flyway.enabled=false`). **Значит мёрж PR «как есть» не запускает ни одной миграции** — runtime-риска нет. Риск материализуется только когда кто-то перенесёт файлы в `db/migration/` с реальными версиями и депloys с включённым Flyway.
2. **TWINS-661 (V1.4.138) уже делал похожий ремонт**, но по 5 таблицам (без `twin_factory_trigger`), удалял неиспользуемые set'ы, ставил `twin_factory_id NOT NULL` + индекс `idx_twin_factory_condition_set_factory`. TWINS-879 — второй проход: закрывает дыру с trigger, добавляет enforcement (FK + триггеры) и счётчики.
3. **Индексы для нового FK уже есть** (TWINS-661) — автор справедливо не дублирует.
4. **Приложение УЖЕ поддерживает инвариант** в clone-флоу: все 6 `Factory*DuplicateService` через `factoryConditionSetDuplicateService.lookupOrCollect(...)` клонируют set под target-фабрику. Триггер лишь закрепляет это в БД → риск регрессии для клонирования низкий.

---

## Что делает PR

| Файл | Назначение |
|---|---|
| `.00 orphan_factory.sql` | Процедура `fix_twin_factory_condition_set_orphan_factory()`: цикл по всем condition_set; 6-way UNION ссылок; репарент orphan; клон shared-set + child conditions; репоинт ссылок; **RAISE EXCEPTION** на unused-orphan (без owner) |
| `.01 factory_match_validation.sql` | FK `condition_set.twin_factory_id → twin_factory(id)` (без ON DELETE); BEFORE-триггеры match-check на 6 таблицах; `lock_check` v1 (6-way UNION ALL EXISTS) запрещает перенос set в другую фабрику после начала использования |
| `.02 usage_counter.sql` | 6 колонок `usage_count_* integer NOT NULL DEFAULT 0`; init-процедура (цикл N×6 COUNT); AFTER-триггеры; `usage_adjust` |
| `.03 lock_check_via_counters.sql` | Переопределяет `lock_check`: вместо 6-way UNION читает сумму `usage_count_*` (O(1)) |

---

## Состав панели

| Эксперт | Линза | Вердикт |
|---|---|---|
| 🎯 Марина «Скальпель» (ядро) | Adversarial / Devil's Advocate | **BLOCK** (7 условий) |
| 🔭 Игорь «Телескоп» (ядро) | Системные эффекты, NFR, coupling | Условный Approve (P0: F4/F10/audit; P1: пересмотреть счётчики) |
| 🗄️ Тимур «Индекс» (data) | Schema/migration safety, DBA | Request changes → Approve (3 фикса) |
| ⏱️ Виктор «Секундомер» (perf) | Trigger overhead, locks, bulk | Условный merge (init→aggregate, baseline, rehearsal) |
| ☕ Дмитрий «Бин» (java) | app↔DB совместимость, JPA | Merge с условиями (B1 clone-test, dry-run, accept 500) |

---

## Конвергентные находки (must-fix, поддержаны большинством)

### C1. Нарушение конвенции idempotency (5/5)
`ADD COLUMN` без `IF NOT EXISTS` (файл 02, 6 шт.), `ADD CONSTRAINT` FK без guard (файл 01), `CREATE TRIGGER` без guard (файлы 01/02). Нарушает **CLAUDE.md** («Use IF NOT EXISTS») и прецеденты V1.4.138/V1.4.130. На retry после partial failure → SQLSTATE 42710. У всех пяти — единственный практический риск «между файлов» при disaster recovery.

### C2. N+1 в init-процедуре счётчиков (4/5)
`init_twin_factory_condition_set_usage_counts()` — цикл по всем set'ам, 6 коррелированных COUNT на каждый = O(N×6). Эталон V1.4.138 делал тот же backfill одним CTE+UNION. Замена на aggregate UPDATE — один проход по 6 индексам.

### C3. Дрифт денормализованных счётчиков без reconciliation (4/5)
Векторы дрифта: `session_replication_role = replica` (restore, логическая репликация), `TRUNCATE` (AFTER DELETE не срабатывает), ручной SQL, future schema drift. **Усиливается файлом 03**: `lock_check` теперь полностью делегирован счётчикам → дрифт вниз = lock_check пропускает перенос занятого set'а = **инвариант нарушен ровно тем, что триггер должен предотвращать**.

### C4. Версии-плейсхолдеры `V1.4.xx0.00-.03` (5/5)
Должны получить реальные последовательные версии перед продвижением из backlog (комментарии ссылаются на `V1.4.320.x`; следующий свободный — проверить в `db/migration/`).

### C5. Недетерминированный выбор keep-factory (Тимур m6)
`array_agg(distinct owner_factory_id)` без `ORDER BY` → `v_candidates[1]` случаен → backfill невоспроизводим между окружениями (какая фабрика станет владельцем оригинала — зависит от плана).

---

## Точки напряжения и разрешение (Раунды 2-3)

### ① Счётчики (02+03): оставить или выкинуть?
- **Игорь (ADR-003):** выкинуть — `lock_check` стреляет только при UPDATE `twin_factory_id` (редко), UNION дешев; счётчики тащат дрифт/coupling/270+ строк.
- **Дмитрий разрешил спор фактом:** `@Transient inFactory*UsagesCount` в entity заполняются **реактивными JPQL COUNT'ами** (`FactoryService.countConditionSetIn*Usages`), **не** из `usage_count_*`. Значит DB-счётчики нужны **только** для O(1) `lock_check` — отдельная оптимизация без других потребителей.
- **Резолюция:** счётчики — оптимизация редкой операции ценой реальной maintenance-нагрузки (дрифт, reconciliation, 6 unmapped entity-колонок, coupling 6 таблиц в 5 местах). Марина и Игорь **независимо** предложили отделить.
- **Рекомендация:** **вынести 02+03 в отдельный PR; мёрджить 00+01 (сам инвариант).** Если оставлять — обязательно добавить idempotent reconciliation-процедуру (см. готовый SQL ниже) и документировать счётчики как canonical source.

### ② B3 — TOCTOU race в lock_check (Марина Blocker)
Сценарий: Tx1 `INSERT branch(set=X, factory=A)` прошёл BEFORE match (видит X.factory=A); конкурентно Tx2 `UPDATE set X.factory A→B` — BEFORE lock_check `EXISTS(branch where set=X)` под READ COMMITTED **не видит** незакоммиченный Tx1 → проходит → X.factory=B закоммичен → после коммита Tx1: `branch(set=X,factory=A)` + `set X.factory=B` = **инвариант нарушен**. Cybertec подтверждает: trigger-based constraints racy без SERIALIZABLE/locks.
- **Дмитрий смягчил:** app clone-flow ремапит set ДО вставки sub-entity → нормальный клонинг race не провоцирует; нужен редкий случай одновременных reparent + insert на одном set'е.
- **Резолюция:** реальный correctness-дефект, но низкая вероятность в проде. **Major (не Blocker).** Mitigation — `pg_advisory_xact_lock` в lock_check, ~5 строк, без побочных эффектов.

### ③ RAISE vs DELETE для orphan unused set'ов (файл 00)
- **Марина:** Blocker — RAISE хард-блокирует деплой; TWINS-661 вместо этого делал `DELETE`. Policy inconsistency.
- **Остальные:** dry-run на prod-копии.
- **Резолюция:** это **deployment-гейт, не код-блокер**. Самый вероятный отказ (Марина PM-1): orphan unused set в проде → Flyway fail → заблокированы ВСЕ последующие миграции. Решение — **pre-flight проверка на проде**:
  ```sql
  SELECT count(*) FROM twin_factory_condition_set cs
  WHERE NOT EXISTS (SELECT 1 FROM twin_factory f WHERE f.id = cs.twin_factory_id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_branch b WHERE b.twin_factory_condition_set_id = cs.id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_eraser e WHERE e.twin_factory_condition_set_id = cs.id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_pipeline p WHERE p.twin_factory_condition_set_id = cs.id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_trigger t WHERE t.twin_factory_condition_set_id = cs.id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_multiplier_filter mf WHERE mf.twin_factory_condition_set_id = cs.id)
    AND NOT EXISTS (SELECT 1 FROM twin_factory_pipeline_step ps WHERE ps.twin_factory_condition_set_id = cs.id);
  ```
  Если 0 → RAISE никогда не стреляет → неактуально. Если >0 → явное командное решение (DELETE как в TWINS-661, либо ручная чистка, либо осознанный fail-fast gate).

### ④ Idempotency — Blocker или Major?
- **Марина:** Blocker. **Тимур/Игорь/Виктор:** Major / P0-must-fix.
- **Резолюция:** ярлык неважен — все согласны, что чинить обязательно. ~15 строк механики. Понижено до «must-fix перед деплоем».

### ⑤ F4 — generic 500 на легитимных сегодня cross-factory операциях
- **Игорь:** P0. **Дмитрий:** project-wide паттерн, не регрессия.
- **Дмитрий прав:** проверено — `ApiController` ловит `Exception` → `ErrorCodeCommon.UNEXPECTED_SERVER_EXCEPTION` → HTTP 500 `msg="error"`; нет `@ExceptionHandler` для `DataIntegrityViolationException`; PSQL-текст идёт только в лог. Так ведёт себя **каждый** существующий `RAISE EXCEPTION` (TWINS-735/738/743/661).
- **Но:** триггеры этого PR стреляют на **легитимных сегодня** REST-операциях (`PUT /private/factory_condition_set/v1` с переносом set; `POST/PUT /private/factory_branch` и аналоги с чужим `conditionSetId`) — плохой UX становится user-facing.
- **Резолюция:** **follow-up PR**, не блок мёрджа. Опционально в этом PR — добавить `validateEntity()` проверки в 6 сервисах (даст `ServiceException` с понятным кодом вместо 500).

---

## Качественные позитивы (нельзя терять при правках)

- ✅ Data-fix логика (файл 00) **зеркальна** app-clone-семантике (`lookupOrCollect`).
- ✅ Clone-INSERT в файле 00 **совпадает колонка-в-колонку** с `TwinFactoryConditionSetEntity.java` (Тимур сверил).
- ✅ match-check **fail-closed**: если set не найден → `NULL is distinct from owner` → RAISE (корректно).
- ✅ Порядок срабатывания триггеров безопасен: файл 00 бежит до FK и counter-триггеров → репарент внутри процедуры не конфликтует.
- ✅ Wrapper-function convention проекта соблюдена; комментарии развёрнутые; `.03` — обоснованная оптимизация.
- ✅ Новый FK переиспользует существующий индекс (TWINS-661).

---

## Чек-лист действий (по приоритету)

### P0 — до деплоя (обязательно)

| # | Действие | Файл | Трудоёмкость |
|---|---|---|---|
| P0-1 | Idempotency guards: `ADD COLUMN IF NOT EXISTS`, DO-блок для `ADD CONSTRAINT`, `drop trigger if exists` перед `create`, `BEGIN/COMMIT` wrapper | 01, 02 | ~15 строк |
| P0-2 | Переписать `init_*` в single-aggregate UPDATE (один проход вместо N×6) | 02 | ~20 строк |
| P0-3 | `array_agg(distinct owner_factory_id ORDER BY owner_factory_id)` — воспроизводимость backfill | 00 | 1 строка |
| P0-4 | Явный `ON DELETE RESTRICT` на новом FK (самодокументируемость; поведение удаления фабрики = behavior change) | 01 | 1 строка |
| P0-5 | `pg_advisory_xact_lock(hashtext('condition_set_reparent::'‖p_id))` в `lock_check` (B3 mitigation) | 01 или 03 | ~5 строк |
| P0-6 | Реальные версии `V1.4.321.0x` (проверить следующий свободный в `db/migration/`) | все | rename |
| P0-7 | Pre-flight проверка orphan-unused на prod (запрос выше); решение по политике если >0 | ops | запрос |
| P0-8 | Integration-test **clone-factory** со всеми 6 sub-entity под PostgreSQL + новые триггеры (Dmitry B1) | test | новый тест |

### P1 — до деплоя (настоятельно)

| # | Действие | Файл |
|---|---|---|
| P1-1 | Idempotent reconciliation-процедура `rebuild_twin_factory_condition_set_usage_counts()` (оставить в БД постоянно, не drop) | 02 (новый) |
| P1-2 | **Решение по счётчикам:** рекомендуем **отделить 02+03 в follow-up PR**; если оставлять — P1-1 обязательно + комментарий в 03 про зависимость инварианта от корректности счётчиков | 02, 03 |
| P1-3 | Dry-run `fix_twin_factory_condition_set_orphan_factory` на prod-копии; зафиксировать `v_fixed_count`/`v_dup_count` | ops |
| P1-4 | Baseline-числа в PR description: `count(*)` condition_set, распределение refs-per-set, замер init-migration на prod-дампе | ops |

### P2 — follow-up (не блок)

| # | Действие |
|---|---|
| P2-1 | App-level `validateEntity()` проверки в 6 сервисах → `ServiceException(CONDITION_SET_FACTORY_MISMATCH)` вместо generic 500 |
| P2-2 | Global DB-exception unwrapping: `UncaughtExceptionFilter.resolveRootException` распаковка `TransactionSystemException→…→PSQLException`, проброс `getServerErrorMessage()` в `statusDetails`; новый `ErrorCodeTwins.DB_CONSTRAINT_VIOLATION` |
| P2-3 | Документация DB-инварианта «condition_set ↔ factory 1:1» в `docs/` (для следующих разработчиков Duplicate-сервисов) |
| P2-4 | Statement-level триггеры (`transition tables`) если известны bulk-load сценарии на 6 таблицах |
| P2-5 | Метрики `pg_stat_database.deadlocks` / `pg_locks` на этих таблицах до/после rollout |

---

## Готовые SQL-фиксы (для автора)

**Idempotency — FK (P0-1):**
```sql
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'twin_factory_condition_set_twin_factory_id_fk'
          AND conrelid = 'twin_factory_condition_set'::regclass
    ) THEN
        ALTER TABLE twin_factory_condition_set
            ADD CONSTRAINT twin_factory_condition_set_twin_factory_id_fk
            FOREIGN KEY (twin_factory_id) REFERENCES twin_factory (id)
            ON DELETE RESTRICT;
    END IF;
END $$;
```

**Idempotency — columns (P0-1) и init → aggregate (P0-2):**
```sql
ALTER TABLE twin_factory_condition_set
    ADD COLUMN IF NOT EXISTS usage_count_branch            integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS usage_count_eraser            integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS usage_count_pipeline          integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS usage_count_trigger           integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS usage_count_multiplier_filter integer NOT NULL DEFAULT 0,
    ADD COLUMN IF NOT EXISTS usage_count_pipeline_step     integer NOT NULL DEFAULT 0;

-- single-pass seed instead of N×6 loop
WITH pivot AS (
    SELECT cs.id,
           (SELECT count(*) FROM twin_factory_branch          b  WHERE b.twin_factory_condition_set_id  = cs.id) AS c_branch,
           (SELECT count(*) FROM twin_factory_eraser          e  WHERE e.twin_factory_condition_set_id  = cs.id) AS c_eraser,
           (SELECT count(*) FROM twin_factory_pipeline        p  WHERE p.twin_factory_condition_set_id  = cs.id) AS c_pipeline,
           (SELECT count(*) FROM twin_factory_trigger         t  WHERE t.twin_factory_condition_set_id  = cs.id) AS c_trigger,
           (SELECT count(*) FROM twin_factory_multiplier_filter mf WHERE mf.twin_factory_condition_set_id = cs.id) AS c_mf,
           (SELECT count(*) FROM twin_factory_pipeline_step   ps WHERE ps.twin_factory_condition_set_id = cs.id) AS c_ps
    FROM twin_factory_condition_set cs
)
UPDATE twin_factory_condition_set s SET
    usage_count_branch = p.c_branch, usage_count_eraser = p.c_eraser,
    usage_count_pipeline = p.c_pipeline, usage_count_trigger = p.c_trigger,
    usage_count_multiplier_filter = p.c_mf, usage_count_pipeline_step = p.c_ps
FROM pivot p WHERE s.id = p.id;
```

**Reconciliation-процедура (P1-1) — оставить в БД постоянно:**
```sql
CREATE OR REPLACE PROCEDURE rebuild_twin_factory_condition_set_usage_counts() LANGUAGE plpgsql AS $$
BEGIN
    WITH agg AS (
        SELECT 'branch' src, twin_factory_condition_set_id cs_id, count(*) cnt FROM twin_factory_branch            GROUP BY 2
        UNION ALL SELECT 'eraser',           twin_factory_condition_set_id, count(*) FROM twin_factory_eraser            GROUP BY 1
        UNION ALL SELECT 'pipeline',         twin_factory_condition_set_id, count(*) FROM twin_factory_pipeline          GROUP BY 1
        UNION ALL SELECT 'trigger',          twin_factory_condition_set_id, count(*) FROM twin_factory_trigger           GROUP BY 1
        UNION ALL SELECT 'multiplier_filter',twin_factory_condition_set_id, count(*) FROM twin_factory_multiplier_filter GROUP BY 1
        UNION ALL SELECT 'pipeline_step',    twin_factory_condition_set_id, count(*) FROM twin_factory_pipeline_step     GROUP BY 1
    ), pivot AS (
        SELECT cs_id,
            sum(CASE WHEN src='branch'            THEN cnt ELSE 0 END) AS c_branch,
            sum(CASE WHEN src='eraser'            THEN cnt ELSE 0 END) AS c_eraser,
            sum(CASE WHEN src='pipeline'          THEN cnt ELSE 0 END) AS c_pipeline,
            sum(CASE WHEN src='trigger'           THEN cnt ELSE 0 END) AS c_trigger,
            sum(CASE WHEN src='multiplier_filter' THEN cnt ELSE 0 END) AS c_mf,
            sum(CASE WHEN src='pipeline_step'     THEN cnt ELSE 0 END) AS c_ps
        FROM agg GROUP BY cs_id
    )
    UPDATE twin_factory_condition_set cs SET
        usage_count_branch = COALESCE(p.c_branch,0), usage_count_eraser = COALESCE(p.c_eraser,0),
        usage_count_pipeline = COALESCE(p.c_pipeline,0), usage_count_trigger = COALESCE(p.c_trigger,0),
        usage_count_multiplier_filter = COALESCE(p.c_mf,0), usage_count_pipeline_step = COALESCE(p.c_ps,0)
    FROM pivot p WHERE cs.id = p.cs_id;

    UPDATE twin_factory_condition_set SET
        usage_count_branch=0, usage_count_eraser=0, usage_count_pipeline=0,
        usage_count_trigger=0, usage_count_multiplier_filter=0, usage_count_pipeline_step=0
    WHERE NOT EXISTS (SELECT 1 FROM (
        SELECT twin_factory_condition_set_id FROM twin_factory_branch WHERE twin_factory_condition_set_id IS NOT NULL
        UNION SELECT twin_factory_condition_set_id FROM twin_factory_eraser WHERE twin_factory_condition_set_id IS NOT NULL
        UNION SELECT twin_factory_condition_set_id FROM twin_factory_pipeline WHERE twin_factory_condition_set_id IS NOT NULL
        UNION SELECT twin_factory_condition_set_id FROM twin_factory_trigger WHERE twin_factory_condition_set_id IS NOT NULL
        UNION SELECT twin_factory_condition_set_id FROM twin_factory_multiplier_filter WHERE twin_factory_condition_set_id IS NOT NULL
        UNION SELECT twin_factory_condition_set_id FROM twin_factory_pipeline_step WHERE twin_factory_condition_set_id IS NOT NULL
    ) x WHERE x.twin_factory_condition_set_id = twin_factory_condition_set.id);
END $$;
```

**B3 mitigation — advisory lock в lock_check (P0-5):**
```sql
-- в начало twin_factory_condition_set_factory_lock_check, после early-return на неизменённый factory_id:
PERFORM pg_advisory_xact_lock(hashtext('twins879_cs_reparent::' || p_condition_set_id::text));
```

---

## Quality gates (пройдены)

- [x] Все 5 экспертов высказались
- [x] Марина нашла контраргументы (BLOCK + B3 race) — дискуссия не поверхностна
- [x] Каждый эксперт применил свои antipatterns (Тимур — денормализация/idempotency; Виктор — trigger overhead/N+1; Дмитрий — N+1/JPA mapping; Игорь — coupling/long-term)
- [x] Рекомендации конкретные (SQL-сниппеты, file:line)
- [x] Риски имеют mitigation
- [x] ≥2 веб-источника на эксперта (Cybertec, Flyway docs, Baeldung, squawk, TigerData и др.)
- [x] Разногласия документированы (severity idempotency, keep/drop счётчиков, B3 severity)

---

## Источники (ключевые)

- [Cybertec — Broken FKs / trigger race conditions](https://www.cybertec-postgresql.com/en/broken-foreign-keys-postgresql/)
- [Redgate Flyway — Migration transaction handling](https://documentation.red-gate.com/fd/migration-transaction-handling-273973399.html)
- [PostgreSQL — ADD CONSTRAINT IF NOT EXISTS workaround (SO)](https://stackoverflow.com/questions/74057277/)
- [TigerData — Counter Analytics in PostgreSQL (denormalized counters drift)](https://www.tigerdata.com/blog/counter-analytics-in-postgresql-beyond-simple-data-denormalization)
- [Cybertec — PostgreSQL trigger performance](https://www.cybertec-postgresql.com/en/more-on-postgres-trigger-performance/)
- [sqlfordevs — Prevent Locking Issues For Updates On Counters](https://sqlfordevs.com/concurrent-updates-locking)
- [Baeldung — Default Column Values in JPA](https://www.baeldung.com/jpa-default-column-values)
- [Baeldung — Spring DataIntegrityViolationException](https://www.baeldung.com/spring-dataintegrityviolationexception)
- [squawk — adding NOT NULL column safely](https://squawkhq.com/docs/adding-not-nullable-field)

---

## Финальная позиция Навигатора

PR решает правильную проблему правильным инструментом (DB-enforced invariant для мульти-протокольной системы REST/gRPC/GraphQL), но реализация **не production-ready** в части эксплуатационной безопасности: не-idempotent DDL, race в lock_check, зависимость инварианта от счётчиков без reconciliation, непокрытый тестом clone-factory.

**Решение конфликта «мёрджить или нет»:**
- Мёрж в `migration_backlog/` **безопасен** (Flyway эти файлы не исполняет) → формально можно принять сейчас.
- **Но ответственно — применить P0-фиксы (механика, ~1-2 часа) перед мёрджем**, а не откладывать на «перед деплоем» — иначе files с известными дефектами осядут в репо и кто-то продвинет их в `db/migration/` без прочтения чек-листа.
- **Счётчики (02+03) вынести в отдельный PR** — это separable оптимизация с самостоятельным design-решением (reconciliation vs отказ).
- **P0-7 (pre-flight orphan) и P0-8 (clone-test) — жёсткие гейты перед деплоем на prod-окружения с боевыми данными.**

**Рекомендация автору:** закрыть P0-1…P0-6 + P0-8 в этом PR (или соседнем до деплоя), отделить 02+03, затем мёрджить 00+01. P0-7 — операционный гейт на деплой.
