# Протокол экспертной панели — TWINS-899

**Дата:** 2026-07-30
**Объект ревью:** коммит `595d74e91` — "TWINS-899: validator set usage counter" (ветка `main`)
**Тип:** Код-ревью (Java/Spring + PostgreSQL триггеры + Flyway-миграция)

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (основной контекст)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot — *подключён: Hibernate/JPA-маппинг trigger-колонки, DTO write-path, N+1*
- **Тимур «Индекс»** — Data/DBA — *подключён: SQL-миграция, индексы, EXPLAIN, идемпотентность, rollback*
- **Виктор «Секундомер»** — Performance — *подключён: write/read path overhead, hot-row contention, @Generated cost*

---

## Краткая суть коммита

Добавляет колонку `usage_count integer NOT NULL DEFAULT 0` на `twin_validator_set`, поддерживаемую 36 PostgreSQL AFTER-триггерами (12 referencing-таблиц × insert/update/delete) через wrapper-функции → `twin_validator_set_usage_adjust(id, delta)`. Backfill — один bulk `UPDATE` с 12 коррелированными `count(*)`. В Java: поле `@Generated(INSERT,UPDATE)` + `insertable=false/updatable=false`; REST отдаёт `usageCount` (read-only) + фильтр поиска `usageCountRange`. **Назначение: display + search-фильтр (информационное), НЕ бизнес-критичная lock-проверка** (в отличие от образца V1.4.327.03).

---

## Исследовательская база (ключевые источники)

- [Hibernate 6 `@Generated` Javadoc](https://docs.hibernate.org/orm/6.6/javadocs/org/hibernate/annotations/Generated.html) — extra SELECT после INSERT/UPDATE *(Дмитрий)*
- [Spring Boot 3/Hibernate 6 — DB-managed field (SO)](https://stackoverflow.com/questions/76853473/) — канон `@Column(insertable=false,updatable=false)` + `@Generated` *(Дмитрий)*
- [Thorben Janssen — 10 Common Hibernate Mistakes](https://thorben-janssen.com/common-hibernate-mistakes-cripple-performance/) — `@Generated` = extra SELECT *(Виктор)*
- [Slotted Counter Pattern — PlanetScale](https://planetscale.com/blog/the-slotted-counter-pattern) — канон hot-row mitigation *(Тимур)*
- [sqlfordevs — concurrent counter updates & locking](https://sqlfordevs.com/concurrent-updates-locking) *(Тимур)*
- [Cybertec — trigger performance](https://www.cybertec-postgresql.com/en/more-on-postgres-trigger-performance/) — row-level AFTER самый дорогой *(Виктор)*
- [PostgreSQL — Partial Indexes](https://www.postgresql.org/docs/current/indexes-partial.html) — «avoid indexing common values» *(Виктор)*
- [Brandur — fast column creation PG11+](https://brandur.org/postgres-default) — `ADD COLUMN NOT NULL DEFAULT` не переписывает таблицу *(Тимур)*
- [DBA.SE — cons of triggers instead of COUNT(*)](https://dba.stackexchange.com/questions/303023/) — drift/maintainability *(Игорь)*
- [Fever Engineering — concurrent inserts/updates](https://medium.com/fever-engineering/why-concurrent-updates-and-inserts-can-severely-impact-postgresql-performance-73b14bad5ee9) — hot-row *(Виктор)*

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» (критик)
**Позиция:** Годен к мерджу с правками, не блокер. Критических багов корректности в штатном режиме нет. Реальные проблемы — эксплуатационные: нет reconcile-процедуры, нет CHECK на negative, вводящий комментарий «тот же паттерн», не-выраженный контракт «все FK покрыты триггером». Drift — не «если», а «когда» (в проекте уже есть ручные SQL-правки в `scripts/sql/`).
**Антипаттерны/риски:** 🔴 вводящий комментарий; 🟡 нет reconcile; 🟡 deadlock AB-BA при встречном reassign; 🟡 нет `CHECK (>=0)`; 🟡 `history_notification`-семантика; 🟡 контракт «FK→триггер» не выражен в коде.
**Вопрос:** есть ли в проекте retry-обёртка над Hibernate для `40P01`?

### Игорь «Телескоп» (аналитик)
**Позиция:** APPROVE с замечаниями. Список 12 источников полон, FK-семантика (CASCADE/RESTRICT/nullable) учтена верно, Hibernate-маппинг — единственно правильный. Бизнес-обоснование (display, не lock-проверка) оправдывает упрощение до unified-колонки. Главный системный долг — отсутствие drift-detection в кодовой базе в принципе (3 миграции накопили ~80 счётчиков без reconciliation). 899 — хороший момент заложить паттерн.
**Риски:** 🟡 D1 дрейф без детекции; 🟡 D2 scalability на history_notification; 🟡 D3 36 одинаковых wrapper-функций; 🟡 D4 нетестированное поле; 🔴 D5 несоответствие комментария.
**Вопрос:** write-volume в `history_notification`?

### Дмитрий «Бин» (Java/Spring)
**Позиция:** Approve с замечаниями. Канонический Hibernate 6 паттерн применён верно, write-path закрыт triple protection (write-DTO без поля + reverse-маппер не трогает + `insertable=false/updatable=false`), N+1 исключён, спецификация переиспользована. Замечания 🟡-уровня. Никаких 🔴 в Java.
**Антипаттерны:** 🟡 нет индекса на `usage_count` (но для конфиг-таблицы не нужен сейчас); 🟡 `EventType.UPDATE` семантически избыточен (триггеры на дочерних таблицах); 🟡 concurrency-точка на parent-row.
**Вопрос:** корректна ли multi-tenant изоляция, что `usage_count` не фильтруется по `domain_id`?

### Тимур «Индекс» (Data/DBA)
**Позиция:** В production не пускать без двух must-fix: (1) отсутствующий FK-индекс на `twin_class_field_action_validation_rule.twin_validator_set_id`, (2) `ANALYZE twin_validator_set` в конце миграции. Желательно до прода: `CHECK (>=0) NOT VALID` + recount-процедура. Hot-row/deadlock — принять как долг с профилем.
**Антипаттерны:** 🔴 нет FK-индекса на 1 из 12 таблиц; 🔴 FOR EACH ROW hot-row на bulk; 🟡 deadlock; 🟡 нет CHECK; 🟡 нет recount (регресс vs 327.03); 🟡 нет ANALYZE; 🟡 backfill на 12 подзапросах вместо UNION ALL+GROUP BY.
**Вопрос:** используется ли `session_replication_role=replica`/`DISABLE TRIGGER` в импорте?

### Виктор «Секундомер» (performance)
**Позиция:** Функционально корректен, следует принятому паттерну. Не мерджил бы как есть — закрыть два перф-пробела: частичный индекс на `usage_count` и снятие/обоснование `@Generated`. Hot-row на глобальном сете — конструктивный риск паттерна (не этого коммита).
**Антипаттерны:** 🔴 hot-row на популярных сетах; 🟡 `@Generated` без baseline; 🟡 нет индекса на usage_count.
**Вопрос:** риск дедлока на update-wrapper с двумя adjust-ами?

### Точки напряжения (карта Навигатора)
1. **`@Generated(UPDATE)`** — Виктор (убрать) vs Дмитрий (оставить, но UPDATE избыточен).
2. **Индекс на `usage_count`** — Виктор (partial `WHERE>0`) vs Дмитрий (не нужен на конфиг-таблице, write-cost).
3. **`history_notification` в счётчике** — все 4: семантика «архив vs использование», неразрешимо без продукта.
4. **Deadlock AB-BA** — Марина/Тимур/Виктор: флаг, но реальность не подтверждена (→ разрешён фактчеком в Round 2: достижим).
5. **FOR EACH ROW vs STATEMENT** — Виктор (ок для конфига) vs Тимур (STATEMENT для bulk).
6. **36 wrapper-функций** — Игорь/Тимур: generic-функция для будущего.

---

## Раунд 2 — Столкновение (резолюции Навигатора)

| # | Тема | Спор | Резолюция |
|---|------|------|-----------|
| T1 | `@Generated(UPDATE)` | Виктор «убрать» vs Дмитрий «оставить» | **Оставить** (консистентность с эталоном перевешивает micro-overhead на конфиг-сущности). UPDATE семантически избыточен (триггеры на дочерних, не на самом сете), но не вредит. Дописать комментарий про нюанс. |
| T2 | Индекс на `usage_count` | Виктор «partial WHERE>0» vs Дмитрий «не нужен, write-cost» | **Отложить** до роста таблицы (>~10k) или горячего фильтра; если добавлять — только partial `WHERE usage_count>0` (нейтрализует write-cost: 0-строки индекс не трогают). Зафиксировать осознанное решение. |
| T3 | `history_notification` | Все 4: архив ≠ использование | **Открытый вопрос для продукта.** Сейчас — уточнить `@Schema` («includes historical references»). Опционально исключить, если продукт скажет. |
| T4 | Deadlock AB-BA | флаг без подтверждения | **Разрешён фактчеком:** SAVE-reverse-мапперы (`...DynamicMarkerSave...`, `...HistoryNotificationSave...`) выставляют FK → update-wrapper **достижим**. Реален, но маловероятен. Дешёвый mitigation: детерминированный lock-order (LEAST/GREATEST). Низкий приоритет. |
| T5 | ROW vs STATEMENT | Виктор «ок» vs Тимур «STATEMENT для bulk» | **Принять ROW** сейчас (конфиг-таблицы, low write). Hot-row — архитектурный долг всего семейства счётчиков, не блокер. |
| T6 | 36 wrapper-функций | Игорь/Тимур: generic | **Не сейчас** (convention-consistency валиден). Поднять на следующем счётчике. |

---

## Раунд 3 — Углубление

Фокус на трёх:
1. **Пропущенный FK-индекс** — независимо подтверждён Тимуром + фактчеком Навигатора (V1.4.243.01 создаёт `field_idx`, `action_idx`, `order_uniq`, но НЕ индекс на `twin_validator_set_id`). 11/12 таблиц покрыты, эта — нет. → must-fix, fold в V1.4.349.01 если миграция ещё не на проде.
2. **Recount-процедура** — регресс vs V1.4.327.03 (там `init_..._usage_counts()` переиспользуемая). Дёшево, даёт ops кнопку ремонта при дрейфе. Стоит добавить (можно переиспользуемой процедурой с UNION ALL+GROUP BY — заодно ускоряет backfill).
3. **`history_notification`** — нужен продукт; пока только документировать в `@Schema`.

---

## Найденные проблемы в коде (с файлами/строками)

| Серьёзность | Проблема | Локация | Кто нашёл |
|---|---|---|---|
| 🔴 Must-fix | Нет индекса на FK `twin_validator_set_id` | `V1.4.243.01__TWINS-806...:14` (колонка есть, индекса нет) → бьёт по backfill в `V1.4.349.01:44` (Seq Scan × N) | Тимур + Навигатор |
| 🔴 Must-fix | Вводящий комментарий «Same pattern as TwinFactoryConditionSetEntity.usageCountPipeline» / «mirroring V1.4.327.03» | `TwinValidatorSetEntity.java` (поле usageCount), SQL-header `V1.4.349.01:26-28` | Марина + Игорь |
| 🟡 Should | Нет `CHECK (usage_count >= 0)` (NOT VALID) | `V1.4.349.01` шаг 1 | Марина + Тимур + Игорь |
| 🟡 Should | Нет `ANALYZE twin_validator_set` после bulk backfill | `V1.4.349.01` (конец файла) | Тимур |
| 🟡 Should | Нет переиспользуемой recount-процедуры (регресс vs 327.03) | `V1.4.349.01` шаг 2 | Марина + Тимур + Игорь |
| 🟡 Should | Нет integration-теста на counter + `usageCountRange` | `core/src/test` (отсутствует) | Игорь + Дмитрий |
| 🟡 Should | `@Schema` для `usageCount` не поясняет семантику (archive-включение) | `TwinValidatorSetDTOv1.java` | Марина + Игорь + Дмитрий |
| 🟢 Nice | Частичный индекс `usage_count WHERE > 0` при росте | `V1.4.349.01` / новая миграция | Виктор (синтез с Дмитрием) |
| 🟢 Nice | Детерминированный lock-order в update-wrapper (LEAST/GREATEST) от AB-BA | `V1.4.349.01` шаг 5, update-обёртки | Марина + Тимур |
| 🟢 Nice | Комментарий про избыточность `EventType.UPDATE` | `TwinValidatorSetEntity.java` | Дмитрий |
| 🟢 Nice | Платформенный drift-detection view + generic counter-helper | будущие миграции | Игорь + Тимур |

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались
- [x] Марина нашла контраргументы: deadlock, negative-drift, history-семантика, вводящий комментарий
- [x] Антипаттерны проверены каждым (нет FK-индекса, hot-row, денормализация-без-reconcile)
- [x] Рекомендации конкретные (`CHECK ... NOT VALID`, partial index `WHERE > 0`, `LEAST/GREATEST`, `ANALYZE`)
- [x] Риски с mitigation
- [x] Источники с URL: 20+
- [x] Разногласия T1–T6 документированы с позициями сторон

---

## Синтез

### Ключевые выводы
1. **Критических багов корректности нет** в штатном режиме: триггеры аккуратны, FK-семантика учтена, Hibernate-маппинг — канонический, write-path закрыт triple protection, N+1 исключён, миграция идемпотентна. Реализация — выше среднего (самодокументирующийся SQL, корректный backfill одним bulk-UPDATE).
2. **Единственный функциональный must-fix — пропущенный FK-индекс** на `twin_class_field_action_validation_rule.twin_validator_set_id` (11/12 таблиц покрыты, эта нет; нарушение CLAUDE.md + Seq Scan × N в backfill).
3. **Главный эксплуатационный пробел — отсутствие reconciliation/recount** (регресс vs образца V1.4.327.03): при любом дрейфе (DBA-скрипты, `pg_restore --disable-triggers`, баг) чинить только ручным SQL. Это платформенный долг (3 миграции, ~80 счётчиков без drift-detection).

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто |
|---|---|---|---|---|
| 1 | Добавить FK-индекс `idx_..._twin_validator_set_id` на `twin_class_field_action_validation_rule` | 🔴 Критический (must-fix) | Violation CLAUDE.md + Seq Scan × N в backfill | Тимур |
| 2 | Поправить вводящий комментарий: «simplified variant, single unified counter» (в `TwinValidatorSetEntity.java` и SQL-header) | 🔴 Критический (must-fix) | Документационный долг; будущий maintainer будет искать несуществующую аналогию | Марина + Игорь |
| 3 | `ALTER TABLE ... ADD CONSTRAINT ... CHECK (usage_count >= 0) NOT VALID` | 🟡 Высокий | Дешёвый guard, превращает тихий дрейф в громкую ошибку | Марина + Тимур + Игорь |
| 4 | `ANALYZE twin_validator_set;` в конце миграции | 🟡 Высокий | Свежие stats для planner по новой колонке + range-фильтру | Тимур |
| 5 | Переиспользуемая `procedure recount_twin_validator_set_usage()` (UNION ALL+GROUP BY) + вызов из миграции вместо inline backfill | 🟡 Высокий | Regression vs 327.03; ops-кнопка ремонта; ускоряет backfill | Марина + Тимур + Игорь |
| 6 | Integration-тест (Testcontainers): create set → assert 0 → insert child → assert 1 → test `usageCountRange` | 🟡 Высокий | Regression-защита маппера/спецификации | Игорь + Дмитрий |
| 7 | Уточнить `@Schema(usageCount)` — «includes historical references from history_notification» | 🟡 Высокий | Явная семантика до прода | Марина + Игорь + Дмитрий |
| 8 | Частичный индекс `usage_count WHERE > 0` при росте таблицы (>~10k) или горячем фильтре | 🟢 Средний | Neutralизует write-cost, помогает meaningful-запросам | Виктор (синтез с Дмитрием) |
| 9 | Детерминированный lock-order (LEAST/GREATEST) в update-wrapper от AB-BA | 🟢 Низкий | Реален, но маловероятен; дешёвая страховка | Марина + Тимур |
| 10 | Комментарий про избыточность `EventType.UPDATE` | 🟢 Низкий | Ясность для будущего maintainer'а | Дмитрий |
| 11 | Платформенный drift-detection view + generic counter-helper для семейства счётчиков | 🟢 Низкий (отдельный тикет) | 3 миграции накопили долг | Игорь + Тимур |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|---|---|---|---|---|
| Drift счётчика (DBA-скрипты/restore в обход триггеров) | Средняя | Среднее (тихий; чинить ручным SQL) | recount-процедура (#5) + CHECK (#3) | DBA |
| Hot-row contention на популярном сете при bulk-операциях | Низкая (сейчас) | Среднее (10x load) | FOR EACH STATEMENT если профиль покажет; принять как долг | Backend |
| AB-BA deadlock при встречном FK-reassign | Низкая | Среднее (40P01, retry) | lock-order (#9) или app-retry | Backend |
| `history_notification` раздувает «usage» архивом | Средняя | Низкое (семантика UX) | продукт-решение + @Schema (#7) | Product |
| Negative `usage_count` | Низкая | Низкое | CHECK (#3) | DBA |
| Stale `usageCount` в PersistenceContext | Высокая | Низкое (display-only) | accept; refresh точечно при show | Backend |

### Нерешённые разногласия (нужен внешний ввод)
- **Product:** считать ли `history_notification` «использованием»? Нужен ли per-source breakdown в roadmap (сейчас unified)?
- **Backend/DBA:** используется ли `session_replication_role=replica` / `ALTER TABLE DISABLE TRIGGER` в импорте конфигурации? Если да — drift-сценарий обязателен для runbook.
- **DBA:** prod-размеры `twin_validator_set` и write-volume `history_notification` (определяют: индекс на usage_count, hot-row).
- **Security:** подтвердить, что `usage_count` не нарушает multi-tenant изоляцию (счётчик не домен-фильтрован в триггере; полагается на домен-фильтр search-сервиса).

### Инсайты
- **Расхождение комментария и реализации** — не косметика: 4 эксперта независимо поймали, что «тот же паттерн, что V1.4.327.03» ложно (per-source колонки vs unified). Это самый дешёвый must-fix с самым долгим плечом (предотвращает будущие ошибки по аналогии).
- **Backfill-импровизация Навигатора дала ложную тревогу** («колонки нет → миграция упадёт») из-за слишком строгого grep — снята; но породила реальную находку: отсутствие FK-индекса на 1 из 12 таблиц. Мораль: фактчек обязан быть многосторонним.
- **Семейство счётчиков (327.03/348.01/349.01)** накопило системный долг без drift-detection — 899 — удачный момент заложить платформенный паттерн (recount-view + generic-wrapper).

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Годен к мерджу с правками. Критических багов нет; главная ценность прямо сейчас — CHECK-constraint и recompute-процедура (5 и 30 минут). Зафиксировать дизайн-решение по `history_notification`.
- **Игорь «Телескоп»:** APPROVE с замечаниями. Функционально корректно, упрощение до unified-колонки оправдано stakes-уровнем. Обязать до мержа — правка комментария; остальное в тикет.
- **Дмитрий «Бин»:** Approve с замечаниями. Java-сторона чистая (канонический паттерн, closed write-path, нет N+1). В этом PR добавить integration-тест и решить по `history_notification`.
- **Тимур «Индекс»:** Не пускать в prod без must-fix: FK-индекс + ANALYZE. Желательно CHECK NOT VALID + recount. Hot-row/deadlock — долг с профилем, не на глаз.
- **Виктор «Секундомер»:** Не мерджил бы как есть: закрыть частичный индекс на usage_count и обосновать/снять `@Generated`. Hot-row — риск паттерна, обсуждать на уровне архитектуры счётчиков.

---

## Итоговый вердикт панели

**APPROVE с условиями.** Коммит качественный и функционально корректный — критических багов нет. **До мержа закрыть 2 must-fix** (FK-индекс + комментарий); **в этом PR желательно** CHECK NOT VALID, ANALYZE, recount-процедура, integration-тест, уточнение @Schema; остальное — в отдельные тикеты. Решение по `history_notification` требует продукта.

---

## Источники

1. https://docs.hibernate.org/orm/6.6/javadocs/org/hibernate/annotations/Generated.html
2. https://stackoverflow.com/questions/76853473/spring-boot-3-hibernate-6-how-to-annotate-a-simple-field-that-has-a-db-managed
3. https://discourse.hibernate.org/t/after-upgrading-hibernate-from-v5-to-v6-it-is-not-possible-to-have-columns-with-generated-values-that-are-not-pk/9636
4. https://thorben-janssen.com/common-hibernate-mistakes-cripple-performance/
5. https://planetscale.com/blog/the-slotted-counter-pattern
6. https://sqlfordevs.com/concurrent-updates-locking
7. https://www.cybertec-postgresql.com/en/more-on-postgres-trigger-performance/
8. https://www.postgresql.org/docs/current/indexes-partial.html
9. https://dba.stackexchange.com/questions/312663/postgresql-triggered-update-function-lock-mechanism
10. https://stackoverflow.com/questions/53109765/postgres-trigger-and-row-locking
11. https://brandur.org/postgres-default
12. https://www.depesz.com/2018/04/04/waiting-for-postgresql-11-fast-alter-table-add-column-with-a-non-null-default/
13. https://dba.stackexchange.com/questions/303023/what-are-the-cons-of-using-triggers-in-place-of-count-for-counting-related-en
14. https://www.tigerdata.com/blog/counter-analytics-in-postgresql-beyond-simple-data-denormalization
15. https://www.postgresql.org/docs/current/trigger-definition.html
16. https://medium.com/fever-engineering/why-concurrent-updates-and-inserts-can-severely-impact-postgresql-performance-73b14bad5ee9
17. https://dba.stackexchange.com/questions/88761/scaling-postgresql-triggers
18. https://github.com/flyway/flyway/issues/1939
19. https://www.red-gate.com/hub/product-learning/flyway/failed-flyway-database-deployments-roll-back-or-fix-forward/
20. https://codemia.io/knowledge-hub/path/please_explain_about_insertablefalse_and_updatablefalse_in_reference_to_the_jpa_column_annotation

---

*Протокол сгенерирован навыком «Экспертная панель»*
