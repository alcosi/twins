# Протокол экспертной панели — код-ревью TWINS-974

**Дата:** 2026-12-17
**Задача:** Код-ревью ветки TWINS-974 (twin main alias, редизайн генерации алиасов) перед мержем в main
**Тип:** Код-ревью
**Диф:** 2 коммита (2d9c0eb95, d6c8b5881), 60 файлов, +1439/−753

---

## Вердикт

**МЕРДЖИТЬ С УСЛОВИЯМИ** (Дмитрий, Тимур, Марина, Игорь — «с условиями»; Виктор — «мерджить»; его MINOR'ы вошли в общий гейт).

- **До мержа в main:** 6 кодовых фиксов (раздел «Merge-гейт»), ~1.5–2 часа суммарно.
- **До релиза (не до мержа):** операционный чек-лист (миграция = cutover, pre-flight prod, down-скрипт, подтверждение FE).
- **Тикетами:** 12 follow-up (раздел «Follow-up»).

### Что в ветке НЕ работает (документированное)

**S-регистр мёртв на пути создания.** `TwinEntity.aliasSpaceId` — `@Generated(INSERT, UPDATE)` (TwinEntity.java:147-149), в памяти до INSERT всегда `null`; `defineMainAliases` читает его до вставки (TwinAliasService.java:173-174) → `twinsBySpace` всегда пуст → **S-алиасы не резервируются никогда**. Твин в спейсе получает main_alias по fallback (C/D/B). Сегодня инертно (0 спейсов во всех БД). Тест маскирует ручным `.setAliasSpaceId()` (TwinAliasServiceTest.java:297-301). Верифицировано Навигатором по исходнику (grep: `setAliasSpaceId` вне TwinEntity не вызывается).

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор (в основном контексте, верификация спорных фактов по исходникам)
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot enterprise — *подключён: Spring-транзакции, proxy-семантика, тесты*
- **Тимур «Индекс»** — DBA / PostgreSQL — *подключён: миграция 137 строк, счётчики, локи, индексы*
- **Виктор «Секундомер»** — performance — *подключён: суть ветки — оптимизация генерации алиасов*

Верификация среды: ветка компилируется (`:twins-core:compileTestJava` — BUILD SUCCESSFUL), `TwinAliasServiceTest` проходит (прогнано Мариной). Shared dev DB (read-only): twin_alias = только B/C/D, 0 T/K/S, 0 archived, 0 space, 0 дублей B.

---

## Исследовательская база

### Ключевые источники
1. The hi/lo algorithm / migrate to pooled — vladmihalcea.com/the-hilo-algorithm, vladmihalcea.com/migrate-hilo-hibernate-pooled — *Виктор, Марина* (блочный резерв = канонический pooled-lo)
2. Reliable low-contention strategy for incrementing a counter — stackoverflow.com/questions/58665614 — *Виктор* (UPDATE…RETURNING на горячей строке)
3. Spring issue #26250: REQUIRES_NEW may cause pool deadlock + Spring tx-propagation docs — *Марина* («Do not use REQUIRES_NEW unless your connection pool is appropriately sized»)
4. Baeldung: Self-Injection With Spring + Spring issue #13096 — *Дмитрий* (self-injection валиден, но непервоклассен)
5. HikariCP About Pool Sizing — github.com/brettwooldridge/HikariCP/wiki/About-Pool-Sizing — *Виктор*
6. Fighting PostgreSQL write amplification with HOT updates (Adyen, dev.to) — *Тимур* (non-HOT backfill domain_id)
7. The Postgres migration that passed every test (weavori.com) — *Тимур* (unique-индексы, падающие на реальных данных)
8. Zero-Downtime Patterns / Expand-Contract (softwareinterviews.com и др.) — *Игорь* (cutover vs expand/contract)
9. ON CONFLICT semantics: pg-mem #353, reddit r/PostgreSQL — *Марина* (conflict target определяет, какой constraint перехватывается)
10. pgjdbc reWriteBatchedInserts benchmarks (tigerdata.com) — *Виктор* (в URL проекта уже включён)

### Ключевые факты (проверены)
- `ON CONFLICT ("id") DO NOTHING` (AdvancedEntityManager.java:230) не подавляет нарушения `twin_alias_d_c_s`/`twin_alias_b_k` → fail-fast, молчаливой потери строк **нет** (спор Игоря vs Тимура/Марины разрешён по исходнику).
- HikariCP: `maximum-pool-size=50`, `connection-timeout=10000` (application.properties:47) — предпосылка «default 10» опровергнута.
- Поиск по алиасу: реализован только `mainAliasList` (TwinSearch.java:41, spec checkFieldLikeIn); `mainAliasLike` в коде не существует вовсе — like-режим из плана §6.5 не реализован.
- Backfill-массивы preference в миграции сверены с `AliasGeneratorDefault.preference` — полное совпадение (Тимур).

---

## Раунд 1 — независимые позиции (сводка)

| Эксперт | Вердикт | Ключевая находка |
|---|---|---|
| **Виктор** | Мерджить | Замер §4: алиас-фаза 1776–2929 мс → 240–398 мс на 1000 твинов (4.4–10.7×); commits 3000→2/stage; латентность API не регрессирует (старый `.get()` и так блокировал — «eventual consistency была иллюзией»); log.info и extractProperties в цикле под class-локом; ноль метрик |
| **Дмитрий** | С условиями | `reserveSpaceNumbers` не может вернуть null (queryForObject → исключение, ветка skip мёртва, тест маскирует моком); потерян ErrorCode 10803; REQUIRES_NEW не покрыт тестами; SpaceEntity.aliasCounter writable; кириллица в имени миграции |
| **Тимур** | С условиями | Подтвердил null-баг DAO; SpaceEntity MAJOR; CREATE UNIQUE INDEX без pre-check дублей и без ANALYZE; rolling-deploy невозможен; миграция в остальном грамотная (preference-массивы сверены, лок-порядок детерминирован, конвенция UUID соблюдена) |
| **Марина** | С условиями | **S-регистр мёртв** (@Generated до INSERT); второй null-маскирующийся стаб; raw duplicate key после сгоревших D-номеров; T/K enum vs легаси-строки; findTwinByAlias 2-строки; example="K" |
| **Игорь** | С условиями | Миграция = cutover без окна совместимости (validate, NOT NULL без DEFAULT, drop колонок); полная карта зависимостей; ATAM; FE contract break требует подтверждения; onClassChange = 3–5 дней техдолга |

### Точки напряжения → разрешение
1. **ON CONFLICT глотает конфликты значений?** Игорь да / Тимур+Марина нет → **разрешено по исходнику: нет** (fail-fast). MAJOR Игоря → NIT (мёртвый conflict-таргет + игнорируемый `int[][]`).
2. **REQUIRES_NEW = pool exhaustion?** Виктор «нереалистично» / Марина MAJOR (~25 порог) / Игорь MAJOR (default 10 — **опровергнуто**: пул 50) → принятый риск + инвариант в конфиге + мониторинг.
3. **log.info: MINOR или MAJOR?** Виктор MINOR / Дмитрий MAJOR → гейт до мержа (дёшево, противоречит цели ветки).
4. **S-путь:** уникальная находка Марины, подтверждена Навигатором → defer с обязательной документацией.

---

## Раунд 2 — Столкновение (итоги)

- Консенсус: ТП-1 (после верификации), ТП-2 (defer + документация), ТП-4 (фикс до мержа), ТП-5 (рамка «до мержа» vs «до релиза» — мерж в main ≠ релиз, миграция в backlog переносится вручную).
- Снято уточнением фактов: ТП-3 (пул 50).
- Родилось в споре: возврат кода ошибки 10803; ложное тестовое покрытие (S-ветка, null-ветка DAO).
- Расколов не осталось; разногласия калибровки серьёзности зафиксированы.

## Раунд 3 — Углубление (итоги)

Финальная сборка merge-checklist. Контраргумент Марины к «мерджить» принят: в ветке не работает заявленная фича S — вынесено в протокол отдельным пунктом первой строкой вердикта.

---

## Найденные проблемы в коде (консолидировано, дедуплицировано)

### Merge-гейт — исправить ДО мержа (~1.5–2 часа суммарно)

| # | Серьёзность | Проблема | Локация | Фикс |
|---|---|---|---|---|
| 1 | MAJOR (3× независимо: Д/Т/М) | `reserveSpaceNumbers` обещает `@return null` при отсутствии space-строки, но `queryForObject` на 0 строк кидает `EmptyResultDataAccessException` — ветка skip в сервисе недостижима, dangling `alias_space_id` → невнятный 500. Unit-тест маскирует: `thenReturn(null)` (TwinAliasServiceTest.java:292) | TwinAliasCounterDao.java:60-66; TwinAliasService.java:197-203 | `jdbcTemplate.query(...)` → null при пустом списке (или catch конкретного исключения). Тест после фикса становится правдивым |
| 2 | MAJOR (верифицировано Навигатором) | S-регистр мёртв: `aliasSpaceId` `@Generated`, до INSERT всегда null → S не резервируется никогда (см. «Что НЕ работает») | TwinEntity.java:146-149; TwinAliasService.java:173-174 | TODO-комментарий в `defineMainAliases` + правка плана §8 («S implemented» → «deferred») + тикет follow-up №1. Тест S-ветки пометить как покрывающий будущий контракт |
| 3 | MAJOR (4×: Д/Т/М/И) | `SpaceEntity.aliasCounter` без `insertable=false, updatable=false` — план §6.1 требует read-only для native-SQL счётчиков (для `TwinClassEntity.domainAliasCounter` сделано); первый будущий `save(SpaceEntity)` откатит зарезервированный блок stale-значением | SpaceEntity.java:33-36 (контраст: TwinClassEntity.java:131-135) | Две аннотации |
| 4 | MAJOR (Д) | Потерян `ErrorCodeTwins.TWIN_ALIASES_CREATION` (10803): try/catch вокруг алиас-фазы убран → коллизия значения (кастомный генератор) = сырой `BatchUpdateException`/`DataIntegrityViolationException` → generic 500 без адреса виновного твина | TwinService.java (saveStageWithAliases / makeBatchCreateResult); ErrorCodeTwins.java:102 | Обернуть фазу алиасов в try/catch → `ServiceException(10803)` с twin id в сообщении |
| 5 | MINOR→гейт (В МАJOR, Д MAJOR) | `log.info` на каждый твин + `extractProperties` (без кэша) на каждый вызов — выполняются ПОД локом `twin_class` в creation-tx, удлиняя окно, которое ветка сокращает; bulk 10k → 10k INFO-строк | AliasGenerator.java:37-38; цикл TwinAliasService.java:210-218 | Лог per-class (при промахе кэша `generators`) или DEBUG; properties резолвить один раз на класс |
| 6 | MINOR (М/И) | Публичный контракт featurer-параметра врёт: regexp `D\|C\|B\|S\|M`, но `example = "K"` и description упоминает T/K; `TwinAliasDTOv1.type` @Schema упоминает «S/K/T» | FeaturerParamStringTwinsAliasType.java:11-13; TwinAliasDTOv1 | Поправить тексты/example |

### Релизный гейт — ДО накатки на prod (мерж не блокирует)

| # | Риск | Действие |
|---|---|---|
| 7 | **Миграция = cutover, окна совместимости нет**: старый код + новая схема не стартует (`ddl-auto=validate`, drop `space.domain_alias_counter`/`business_account_alias_counter`, drop `face_nb001_menu_item.key`, NOT NULL `alias_generator_featurer_id` без DEFAULT); новый код + старая схема тоже не стартует | Зафиксировать порядок релиза: **погасить старые узлы → миграция → деплой**. Подготовить down-скрипт (restore space-колонок, menu key, снять NOT NULL) |
| 8 | Уникальные индексы падают на грязных данных; T/K легаси-строки → `IllegalArgumentException` на `loadAliases` (enum без T/K при `@Enumerated(STRING)`); конфиги феатуреров со значением K/T упадут на валидации regexp | Pre-flight на prod-копии: `select twin_alias_type_id, count(*) from twin_alias where twin_alias_type_id in ('T','K','S') group by 1`; дубли B по (domain_id, business_account_id, alias_value); K-only/T-only твины; grep конфигов феатуреров на K/T. Dev/local проверены (чисто), prod — нет |
| 9 | После двух полнотабличных backfill нет `ANALYZE` → stale statistics для планов по `twin_alias_b_k` (индекс начнёт использоваться впервые) | Добавить `ANALYZE twin, twin_alias` в конец миграции или сразу после |
| 10 | `CREATE UNIQUE INDEX` без CONCURRENTLY + FK-валидация держат блокировки на время билда | На текущих объёмах (десятки тысяч строк) — секунды; на prod снять `pg_total_relation_size` и заложить время в окно |
| 11 | FE contract break принят со слов плана, FE-код не проверен: `aliases: Set<String>` → `Collection<TwinAliasDTOv1>`; `twinAliasMode` значения → `Enum.valueOf` в резолвере даст 500 на старых значениях; NB001 меню/breadcrumbs теряют `key`, переходят на `targetTwin` DTO (SHORT = mainAlias) | Подтвердить у FE до релиза; координированный релиз BE+FE для NB001 |
| 12 | Кириллическое «ххх» в имени файла миграции — Flyway не распарсит, поиск по "xxx" не найдёт | При переносе из backlog переименовать в ASCII-версию (V1.4.409.01 или следующий номер по регламенту) |

### Follow-up — тикетами

| # | Тема | Суть | Оценка |
|---|---|---|---|
| 1 | Активация S-регистра | Вычислять ожидаемый `alias_space_id` в памяти до генератора (head-twin/space-иерархия) | в пакете с №2 |
| 2 | `onClassChange`/`onSpaceChange` | Мёртвый API: смена класса твина (TwinUpdateClassService.java:71-74 todo) оставляет main_alias/алиасы от старого класса; накопление рассогласованных данных | 3–5 дней |
| 3 | Integration-тест | REQUIRES_NEW-граница не исполняется ни одним тестом (`ReflectionTestUtils.setField(self, raw)`); нужен 1 testcontainers-тест: внешний rollback после reserveDomainNumbers → D-счётчик вырос, twin отсутствует | 0.5–1 день |
| 4 | Метрики | Micrometer Timer/Counter на `defineMainAliases`/`createAliases`; `twin_alias.rows`, `twin_alias.block.size`, gapped-D-numbers (rollback после резерва — сейчас ненаблюдаемо) | 0.5 дня |
| 5 | Валидация генератора | Кастомный генератор может вернуть константу/чужое значение → raw 500 + сожжённые D-номера; `findTwinByAlias` может вернуть 2 строки (M domain-scope + B BA-scope с одинаковым значением) → `IncorrectResultSizeDataAccessException` | 1 день |
| 6 | Индекс `twin(main_alias)` | Поиск `mainAliasList` без индекса (паритет с external_id — осознанно); b-tree/pg_trgm по факту нагрузки. Зафиксировать: like-режим (§6.5 плана) не реализован — только точный список | 0.5 дня по факту |
| 7 | Инвариант пула | Комментарий в конфиге: `maxPool > 2 × пик одновременных созданий`; мониторинг активных коннектов; вариант A (UPDATE main_alias) — задний карман | 1 час |
| 8 | Perf-харнесс | JDBC-replay скрипт из §4 в репо — чтобы следующий рефакторинг не сжёг baseline молча | 0.5 дня |
| 9 | Дедлок-сортировка | `reserveDomainNumbers` итерирует LinkedHashMap; при появлении кросс-доменных стадий нужна сортировка ключей | по факту |
| 10 | Down-скрипт миграции | Restore space-колонок, menu key, снятие NOT NULL — обязателен при cutover-характере | 0.5 дня |
| 11 | Драфт-путь | `DraftService` → `createTwin(collector)` создаёт твины без алиасов и main_alias (паритет с main) — постоянная дыра инварианта; задокументировать | документация |
| 12 | Мёртвый conflict-таргет | `insertOnConflictDoNothing(aliases, [id])`: id всегда свежие → ON CONFLICT (id) no-op; `batchUpdate` `int[][]` игнорируется. Либо убрать DO NOTHING, либо ассертить сумму affected | NIT, попутно |

---

## Количественная модель (Виктор, OLD vs NEW)

| Метрика | OLD (main) | NEW (HEAD) |
|---|---|---|
| Round-trips, 1 твин | 7 (4 функции с embedded `commit;` + 3 read-back) | 3–4 |
| Round-trips, stage 100 / 1000 / 10000 | ~300–400 / ~3000 / ~30000–40000 | 3 / ~7 / ~44 (оценка) |
| Commits (fsync), stage N | ≈ N×(2..4) | **2** |
| Алиас-фаза, 1000 твинов | 1776–2929 мс | **240–398 мс** (4.4–10.7×) |
| Lock hold `domain` | per-twin, ~N приобретений | 1 UPDATE + commit ≈ 0.3–0.7 мс/stage |
| Латентность API создания | @Async с `.get()` — ответ ждал алиасы | синхронно, работы меньше — **регрессии нет** |
| Соединения на стадию | 1 + 1 (@Async) | 2 в мс-окне D-резерва (пул 50) |

Замеры — план §4 (JDBC replay, PG 16.2, SSD, commit 0.2–0.35 мс). Следующее горлышко после этой ветки: триггер `update_twin_class_twin_counter` (COUNT(*) per insert, 3–4 с на 1000 твинов).

---

## ATAM (Игорь, сокращённо)

| Решение | Выигрыш | Цена | Вердикт |
|---|---|---|---|
| Алиасы в creation-tx (минус @Async и embedded commit) | Атомарность twin+aliases; латентность batch 100: 194–401→25–41 мс | Длиннее держится conn1 | Принять |
| Блочный резерв UPDATE…RETURNING | ×5–7 throughput; 1 RT на тип | Gaps при откате; генератор не «возвращает» номер | Принять |
| D-блок в REQUIRES_NEW | domain заперт на мс вместо 3–4 с | Второе соединение; D-gaps | Принять с инвариантом пула |
| main_alias в INSERT (A2) | Нет POST-UPDATE (−45% фазы) | Генератор до INSERT → породил REQUIRES_NEW; смена класса требует UPDATE-пути | Принять |
| Кастомный main_alias → M-строка | Единая точка резолва lookup | Конфликт значений = raw ошибка (гейт №4) | Принять с обёрткой |
| Единый S-регистр, T/K retired | Убирает dead scopes | S мёртв (гейт №2); enum vs легаси-строки (pre-flight №8) | Принять с документацией |
| Cutover-миграция | Одна миграция, один dry-run | Нет окна отката кода (гейт №7) | Принять с регламентом релиза |

---

## Quality Gates ✓

- [x] Все 5 экспертов высказались
- [x] Марина нашла контраргументы: мёртвый S-путь; собственная гипотеза о молчаливой потере строк опровергнута (steel man)
- [x] Антипаттерны проверены по чеклистам каждым экспертом (найдено: N+1-подобных нет; спам-лог в цикле; пустой результат queryForObject; мёртвый conflict-таргет; ложное тестовое покрытие)
- [x] Рекомендации конкретны (файл:строка + фикс) 
- [x] Риски с mitigation (таблицы выше)
- [x] Источники с URL: 10+ (HikariCP wiki, Mihalcea, Spring #26250/#13096, Adyen HOT, Weavori, SO 58665614 и др.)
- [x] Разногласия документированы и разрешены по исходникам (ON CONFLICT; пул; калибровка log.info)

---

## Синтез

### Ключевые выводы
1. Ветка делает заявленное и делает хорошо: атомарность восстановления + измеренный перф-выигрыш 4.4–10.7×; регрессии латентности API нет.
2. Две «заявленные семантики недостижимы» и обе замаскированы Mockito-стабами: S-регистр (мёртв от рождения) и null-возврат `reserveSpaceNumbers`. Общий диагноз: unit-тесты проверяют математику блоков отлично, но транзакционный и DAO-слой не покрыты вовсе.
3. Миграция — cutover: код корректен, но релиз требует регламента (stop→migrate→start, pre-flight prod, down-скрипт, FE-подтверждение).

### Инсайты
- «Асинхронность» старого пути была иллюзией: `.get()` блокировал ответ ещё на main — удаление @Async не контрактный сдвиг, а честность.
- `ON CONFLICT (id) DO NOTHING` с генерируемыми UUID — мёртвый код, который случайно спасает целостность (не глотает реальные конфликты).
- Тест, стабирующий недостижимое поведение, хуже отсутствия теста.

### Нерешённые вопросы (вне полномочий панели)
- FE-подтверждение contract break (aliases DTO, twinAliasMode, NB001 key→mainAlias) — требуется ответ фронтенда.
- Реальные объёмы twin_alias на prod — для оценки окна индекс-билда.

---

## Финальные позиции экспертов

- **Виктор «Секундомер»:** мерджить — перф-цель достигнута и замерена, пул 50 снимает риск REQUIRES_NEW; лог и extractProperties вынести из цикла до мержа, метрики — тикетом.
- **Дмитрий «Бин»:** мерджить с условиями — DAO null-фикс, 10803, лог до мержа; integration-тест REQUIRES_NEW и остальное тикетами; «happy path проверен, frontier — нет».
- **Тимур «Индекс»:** мерджить с условиями — код и миграция грамотны; null-фикс, read-only space-счётчик, pre-flight дублей, ANALYZE и stop-migrate-start в релизный регламент.
- **Марина «Скальпель»:** мерджить с условиями — данных, ломающихся сегодня, нет; обязательны rename миграции, null-фикс, example="K" и явное признание S deferred; иначе следующий разработчик будет искать призрак.
- **Игорь «Телескоп»:** мерджить с условиями — до мержа кодовые фиксы, до релиза cutover-регламент + FE-подтверждение + down-скрипт; тикет на onClassChange завести до мержа.

---

*Протокол сгенерирован навыком «Экспертная панель»; спорные факты верифицированы по исходникам (AdvancedEntityManager.java:230, TwinEntity.java:147-149, application.properties:47, grep setAliasSpaceId / mainAliasLike).*

---

## Контроль merge-гейта — повторная проверка 2026-12-18 (после фиксов)

Вердикт повторной проверки: **мержить можно** — пункты 1–4 и 6 закрыты, пункт 5 осознанно пропущен владельцем ветки. Релизный гейт (7–12) не изменился и мерж не блокирует.

| # | Статус | Чем подтверждено (по коду ветки) |
|---|---|---|
| 1 | ✓ | `TwinAliasCounterDao.reserveSpaceNumbers` — `jdbcTemplate.query(...)`, пустой результат → `null`; `TwinAliasService.defineMainAliases` при `null` пропускает S-алиасы с warn, остальные алиасы создаются |
| 2 | ✓ (сверх запроса ревью: не TODO, а реализация) | S-регистр оживлён: `TwinAliasService.resolveAliasSpaces` вычисляет `alias_space_id` в памяти до INSERT — флаг `alias_space` класса (твин сам себе space) → иначе `alias_space_id` head'а из `twin.headTwin` (head твина стадии никогда не бывает твином той же стадии — это зависимость стадии по `TwinService.splitOnStages`, поэтому он уже сохранён; флоу создания и так загружает его в `headTwin` — `TwinService.setHeadSafe`, так что обычно запроса нет, недогруженные добирает `loadHead`). Строка `space` создаётся вместе со space-твином: `SpaceService.createSpaces` → `TwinChangesCollector` → `TwinChangesService.applyChanges` сохраняет её сразу после twins (до этого таблицу `space` не заполнял никто). Тесты S-ветки идут через флаг класса и загруженные head-сущности, а не через стаб DAO |
| 3 | ✓ | `SpaceEntity.aliasCounter`: `insertable = false, updatable = false` |
| 4 | ✓ | Обе фазы (резерв номеров и вставка строк) обёрнуты в try/catch → `ServiceException(ERROR_TWIN_ALIASES_CREATION, 10803)`. Сообщение называет твинов: `TwinService.failedAliasTwins` — твинов с процитированными ошибкой БД alias value / twin id, иначе всех твинов вставки (`TwinServiceFailedAliasTwinsTest`, 5 тестов) |
| 5 | ⏭ пропущено (решение Nikita) | `AliasGenerator.onCreate`: `log.info` и `extractProperties` на каждый твин остаются (строки 37–38) |
| 6 | ✓ | `FeaturerParamStringTwinsAliasType`: regexp `D\|C\|B\|S\|M`, `example = "D"`, описание без T/K; `TwinAliasDTOv1.type` @Schema без «S/K/T» |

Сборка и тесты (JDK 21, полный прогон `test`):
- Ветка: 3085 тестов, 50 падений, 44 skipped. Merge-base `aea8178c0` (прогон в чистом локальном клоне): 3078 тестов, 50 падений, 44 skipped. **Наборы упавших тестов идентичны** — ветка не добавляет ни одного падения.
- 50 фоновых падений есть и на main: 6 integration-классов (19 тестов, Testcontainers — на машине нет Docker) и 31 unit-падение в тестах с незаглушенными зависимостями (NPE вида `this.twinService is null` и т.п.).
- Найдено при проверке и исправлено: `TwinEntityBasicFieldTest.sortableFlagMarksExactlyTheBasicSortFields` падал только на ветке — новое `TwinEntity.BasicField.MAIN_ALIAS` с `sortable = true` (сортер 4107 как у base_name), тест не обновили. `MAIN_ALIAS` добавлен в ожидаемый набор.
- Затронутые классы зелёные: `SpaceServiceTest` (9), `TwinAliasServiceTest` (12), `TwinServiceFailedAliasTwinsTest` (5), `TwinEntityBasicFieldTest` (5).

Упрощение `resolveAliasSpaces` (2026-12-18, по замечанию Nikita к первой версии пункта 2):
- Убрано: вручную собранная карта `stageById` (у `TwinCreateStage` уже есть `getEntitiesKit()`), рекурсивный обход цепочки head, карты-мемо, защита от циклов и приоритет «пресета» `aliasSpaceId`.
- Причина: обход chain внутри стадии был кодом под состояние, которое пайплайн не допускает — head твина стадии всегда уже сохранён (зависимость стадии), значит его материализованный `alias_space_id` из одного запроса `loadAliasSpaceIds` и есть ответ для всей цепочки. Метод стал двумя циклами без рекурсии.
- Тесты переписаны под реалистичные сценарии (сохранённые head'ы как сущности с `aliasSpaceId`, space-твин через флаг класса): `spaceAlias_oneRegisterPerSpace_regardlessOfOwnerType`, `spaceAlias_spaceOfTheHead_isReadFromTheSavedHead` (вместо `spaceAlias_predictedFromHeadHierarchy_beforeInsert`, где моделировалась невозможная цепочка внутри стадии). Прогон трёх затронутых классов (JDK 21): 26 тестов, 0 падений.
- Второй раунд (следующее замечание Nikita): проекция `Map<UUID, UUID> headAliasSpaces = twinService.loadAliasSpaceIds(...)` убрана — head'ы и так есть как сущности (`twin.headTwin`, их загружает `TwinService.setHeadSafe` ради permission schema), значение берется напрямую `twin.getHeadTwin().getAliasSpaceId()`; на случай head'а, которого флоу не загрузил (класс с необязательным head), — один `twinService.loadHead(twins)`, он пропускает уже загруженные. Удалены ставшие ненужными `TwinService.loadAliasSpaceIds` и проекция `TwinRepository.findAliasSpaceViewByIdIn` / `TwinAliasSpaceView`.

Backfill `space` (шаг 9 миграции, после backfill `main_alias`):
- `INSERT INTO space (twin_id, key)` для каждого твина класса с `alias_space = true`; ключ по правилу `SpaceService.spaceKey` (main alias, если он равен D- или C-алиасу твина → неархивный D-алиас → полный id в hex); `alias_counter` = default 0; `ON CONFLICT (twin_id) DO NOTHING`.
- Валидация (scratch-копии): на фикстуре (8 твинов, 5 классов, существующая строка) — exit 0, 5 строк (e1 → `TOOL-C50`, e2 → `WNR-D101`, e4 → id, e6 → `WNR-D104`, e7 → `WNR-D105`), существующая строка сохранена, e3/e8 без строк; на реальных данных — 708 space-твинов → 708 строк, 0 нарушений правила, 0 дублей ключей в домене, повторный прогон вставляет 0.
- Найдено на реальных данных и исправлено в Java и в SQL: срез id (первые 12 hex) не уникален (v7-ids одной миллисекунды делят префикс, сеяные диапазоны отличаются одним сегментом — 4 группы дублей на 11 твинов) → ключ = полный id. Шаги 12–13 в этом прогоне шли по stand-in-таблицам `face_nb001_*` (локальная БД их ещё не имеет).

Релизный гейт — напоминание (мерж не блокирует): 7 — порядок «погасить старые узлы → миграция → деплой» + down-скрипт; 8 — pre-flight на копии prod (строки T/K/S, дубли B); 9 — `ANALYZE twin, twin_alias, space` после миграции (в файле его нет); 10 — замер объёма под билд индексов; 11 — подтверждение contract break у FE; 12 — ✓ частично: файл переименован в ASCII-заглушку `V1.4.xxx.974.01__TWINS-974_nm1_twin_main_alias.sql` (кириллическое «ххх» ушло), при переносе из backlog заменить `xxx` на номер версии по регламенту.

Вне scope (зафиксировано в плане §8): твин, становящийся space-твином через смену класса или включение флага `alias_space` у существующего класса, строку `space` не получает (S пропускается с warn, `loadAliasSpace` на такой разрыв упадёт); драфт-путь `createTwins(stage, collector)` — без алиасов и main_alias (паритет с main); `TwinAliasCounterDao` (plain JDBC) и REQUIRES_NEW-граница unit-тестами не покрыты; Spring-контекст в этой среде не поднимался (нет Docker) — сборка и unit-тесты зелёные.
