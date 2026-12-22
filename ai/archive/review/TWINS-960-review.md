# Протокол экспертной панели

**Дата:** 2026-12-04
**Задача:** Code review ветки TWINS-960 (коммит `1e7c7f0ff`, diff vs main: 82 файла, +1207/−392) — оценка готовности к мержу в main. Фича: storage S/C/U/G APIs (`/private/storage/*` — search/count/group/create/update), базовый класс `GroupRqDTOv1` для ~37 group-request DTO, ренейм `storageFeaturerId` → `storagerFeaturerId`, валидация featurer-параметров на create (`validateAndPrepareFeaturer`) и стандартный `updateEntityFeaturerField` на update, миграция прав `STORAGE_*` (слот 0063).
**Тип:** Код-ревью

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — Модератор-фасилитатор (работал в основном контексте; верифицировал код-факты между раундами)
- **Марина «Скальпель»** — Критик / Devil's Advocate
- **Игорь «Телескоп»** — Системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring архитектор — *Причина подключения: diff — entity/DTO/mapper/service на Java 21 + Spring Boot 3.5*
- **Тимур «Индекс»** — PostgreSQL/DBA — *Причина подключения: Flyway-миграция прав с uuid v5 backfill, грантами, i18n и триггерной материализацией*
- **Олег «Замок»** — Security — *Причина подключения: новые permission-гейты, секреты в featurer params, encrypted-параметры Storager'ов*
- **Виктор «Секундомер»** — Performance — *Причина подключения: batch C/U, search/group-запросы, батчинг, N+1 риски*

---

## Исследовательская база

### Ключевые источники
1. Secret handling and connection security — Ansible Tower Administration Guide — https://docs.ansible.com/ansible-tower/3.6.6/html/administration/secret_handling.html — *Использовали: Марина, Олег (паттерн write-only секретов, плейсхолдер `$encrypted$`)*
2. Secret handling — Ansible AWX community documentation — https://docs.ansible.com/projects/awx/en/24.6.1/administration/secret_handling.html — *Использовали: Марина (актуальная версия того же паттерна)*
3. Secrets Handling — Pulumi Concepts — https://www.pulumi.com/docs/iac/concepts/secrets/ — *Использовали: Марина, Дмитрий (write-only конфигурация, обновление без пересылки секретов)*
4. Дополнительно каждый субагент Раунда 1 приводил 2–4 источника по своей специализации (JSON Schema allOf/наследование DTO, PostgreSQL hstore/GIN, SSRF-гайды, JDBC reWriteBatchedInserts и пр.) — полные списки в отчётах Раунда 1.

### Ключевые факты из исследования
- Ansible Tower: секретные поля credentials при чтении заменяются плейсхолдером `$encrypted$`; при update плейсхолдер/отсутствие значения означает «сохранить текущее» — индустриальный эталон write-only секретов в REST (источник 1, 2).
- Pulumi: secret-конфигурация write-only; обновление стека не требует повторной пересылки секретов (источник 3).
- Верификации модератора в коде (между раундами):
  - `FeaturerService.filterEncryptedParams` (FeaturerService.java:212-223) — **удаляет** ключи из ответа (`removeIf`), не маскирует.
  - `FeaturerService.checkValid(Integer, HashMap, Class)` (FeaturerService.java:368-378) — сигнатура подтверждена; внутри `extractProperties` выбрасывает `INCORRECT_CONFIGURATION` на отсутствующих required-параметрах (:325-336).
  - `EntitySecureFindServiceImpl.updateEntityFeaturerField` (:463-495) — `checkValid` срабатывает **только при смене featurer id**; params-only update валидируется нигде.
  - `FeaturerService.getFeaturerParams(Integer)` (:202) — **public**; encrypted-ключи идентифицируются через `instanceof FeaturerParamEncrypted` (:149) → merge-retention реализуем без правок cambium.
  - `prepareForStore` — идемпотентен (повторное шифрование уже зашифрованного значения безопасно).
  - DDL: `storage.description varchar not null` (V1.3.159.03__TWINS-282_resource_files.sql:7).
  - JDBC: `reWriteBatchedInserts=true` в URL + UUID генерируется в `@PrePersist` → `saveAll` реально батчит.

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» — **MERGE WITH MUST-FIX**
**Позиция:** Ветка мержабельна после устранения BLOCKER'а: params-only update молча затирает обязательные зашифрованные параметры. Цепочка: read отдаёт params без секретов → клиент echo-back → `updateEntityFeaturerField` пропускает `checkValid` (featurer id не менялся) → whole-map replace затирает `s3AccessKey`/`s3SecretKey` → storage мёртв в runtime (500 на файловых операциях). MAJOR: ломающий JSON-ренейм в shipped `StorageDTOv1` (в main с 2026-11-16, релизные теги v1.4.391+).
**Найденные антипаттерны:** silent validation skip; breaking contract change без версионирования; write-path/read-path асимметрия секретов.
**Рекомендуемые паттерны:** merge-retention отсутствующих encrypted-ключей (Ansible Tower `$encrypted$`) + checkValid; минимум — локальный checkValid (reject-400). FE-координация по ренейму, при занятости FE — expand/contract.
**Ключевой вопрос:** декоративен ли `STORAGE_VIEW` (метаданные storage и так видны через relatedObjects под `RESOURCE_VIEW`)?

### Тимур «Индекс» — **MERGE**
**Позиция:** Миграция полностью верифицирована на живой БД: коллизий id нет, слот 0063 свободен, FK-цели существуют, двойной прогон идемпотентен, uuid v5 побитово совпал (namespace `94200000-...`, имена `'TWINS-942:<KEY>:<type>'`), триггерная материализация в `permission_mater_global` работает. Storage = 4 строки — недостающие индексы косметика до ~10k строк/домен (потом pg_trgm GIN + composite).
**Найденные антипаттерны:** pre-existing рассинхрон `bigint` vs `integer` колонки `storager_featurer_id` (не этот PR).
**Рекомендуемые паттерны:** детерминированные backfill id (uuid v5) — эталонно; `on conflict do update set` для i18n/permission + `do nothing` для грантов — корректно.
**Ключевой вопрос:** нужен ли composite index под search-спецификации? (Закрыт Виктором: EXPLAIN ANALYZE — sub-ms, не нужен.)

### Олег «Замок» — **MERGE WITH MUST-FIX**
**Позиция:** Response-пути чисты от секретов, multi-tenancy enforced server-side, IDOR закрыт. Но: MAJOR#1 — тот же update-validation gap (независимое подтверждение). MAJOR#2 (уникальный): впервые клиентский write-path на storager params = платформенные примитивы — `baseLocalPath` (произвольная запись на FS ноды), `s3Uri` (SSRF), `fileSizeLimit=-1` (disk-exhaustion DoS); грант по умолчанию группе Domain admin → **вопрос trust model: domain admin — сторона клиента или оператор платформы?** Must-fix core: `extraParamsValidation`-хуки (path jail, scheme allowlist) ИЛИ задокументированное trust-model решение.
**Найденные антипаттерны:** platform primitives через domain-scoped API; undeclared hstore-ключи утекают в ответ в открытом виде; нет аудита смены конфигурации; batch без верхнего лимита.
**Рекомендуемые паттерны:** `@ProtectedBy` на DETAILED-режим; strict params (отклонять unknown keys); аудит-лог смены storage-конфигурации.
**Ключевой вопрос:** DETAILED без `@ProtectedBy` раскрывает инфраструктурные params — осознанно?

### Игорь «Телескоп» — **MERGE WITH MUST-FIX**
**Позиция:** MAJOR#1 — shipped JSON-ренейм (координация с FE; альтернатива — deprecated `@JsonProperty`-алиас на переходный период). MAJOR#2 — update-validation gap (третье независимое подтверждение). Tech-debt баланс: при устранении двух majors diff гасит больше долга, чем берёт (база `GroupRqDTOv1` убирает ~370 строк дублей).
**Найденные антипаттерны:** `PermissionGroupingRqDTOv1` — неоправданный outlier новой базы; устаревшие docs (`docs/conventions/dto_code_convention.md:319`, `docs/flow/api_create_flow.md:61` всё ещё учат дублировать sort/sortDirection); equals/hashCode drift; `@RelatedObject(name="storageFeaturer")` — осознанное, но недокументированное отступление; SystemIds slot allocation не concurrency-safe между ветками + `on conflict do update set key` может тихо перезаписать чужой permission при коллизии слота.
**Рекомендуемые паттерны:** gate-test на уникальность слотов; ADR-фиксация divergence update-семантики, если будет merge-retention.
**Ключевой вопрос:** TS-codegen для наследования DTO — seamless? (Закрыт самим Игорем: JavaParser-based генератор эмитит `export class X extends Y`; риск allOf только для внешних openapi.json-потребителей.)

### Виктор «Секундомер» — **MERGE**
**Позиция:** Query-бюджеты подтверждены: update = 1 SELECT IN + батчированный UPDATE, ноль featurer-запросов; create = батчированный insert + K дешёвых PK-lookups; search/group = 2 SQL. EXPLAIN ANALYZE: sub-ms на 10k строк, ~1.5 ms на 5000/домен; composite index НЕ нужен. N+1 в checkValid смягчён persistence-context dedup (1 SELECT на distinct featurer за tx, результат отбрасывается — framework follow-up).
**Найденные антипаттерны:** batch-листы и search-листы без `@Size` (прецеденты платформы: TierCreate/UpdateRqDTOv1, PermissionUpdateRqDTOv1, DataListUpdateRqDTOv1 — `@Size(max = 50)`); дефолтная сортировка `createdAt ASC` сомнительна для picker UX.
**Рекомендуемые паттерны:** `@Size(max = 50)`; рассмотреть `createdAt DESC` или `description ASC` как дефолт.
**Ключевой вопрос:** дефолтная сортировка осознанна?

### Дмитрий «Бин» — **MERGE WITH MUST-FIX**
**Позиция:** MAJOR#1 — update-validation gap (четвёртое независимое подтверждение; отмечает: у Storager'ов нет `extraParamsValidation`-override'ов). MAJOR#2 (уникальный): `StorageCreateDTOv1.description` без `@NotNull`, но DDL `storage.description varchar NOT NULL` → 500 вместо 400 и падает весь батч. Фикс checkValid — локально в `updateStorages`; правильный общий фикс — в cambium follow-up.
**Найденные антипаттерны:** 500 вместо 400 (bean validation gap); discarded `featurerRepository.findById().get()` в checkValid:377; redundant `setStoragerFeaturerId` в `StorageRestDTOMapper.map`; equals/hashCode drift; ⚠️ недетерминированное шифрование → спурные UPDATE'ы (мнение, требует проверки EncryptionConfig); нет тестов (платформенная норма).
**Рекомендуемые паттерны:** `@NotNull` на description; `@Size` на batch-листы; `@Valid` — но замечает, что эталонный ResourceSearchController тоже без него (консистентность шаблона).
**Ключевой вопрос:** MANAGE не имплицирует CREATE/UPDATE/VIEW — осознанно? (Закрыт: прецедент RESOURCE — тот же паттерн, платформенная конвенция.)

### Точки напряжения (выявлены Навигатором)
1. **Стратегия фикса update-path** — reject-400 (A) vs merge-retention encrypted-ключей + checkValid (B): Марина «B правильно, A минимум», Олег «A минимум, B идеально», Игорь «A + документация», Дмитрий «A локально».
2. **Severity storager-примитивов** — Олег: must-fix (для SaaS); остальные молча приняли trust model как есть.
3. **Митигейшн ренейма** — Игорь: deprecated dual-emit alias (3 строки, ноль координации); Марина: сначала дешёвый FE-чек, алиас — только если FE уже потребляет.
4. **`@Valid` на search-контроллере** — Марина: добавить; Дмитрий: эталон TWINS-942 тоже без него, divergence от шаблона.

---

## Раунд 2 — Столкновение

### Повестка (от Навигатора)
Четыре точки напряжения выше + пакет тривиальных must-fix правок (`@NotNull`, `@Size`).

### Дискуссия

**Т1 — A (reject) vs B (merge-retention):**

**Марина:** Чистый reject-400 — ловушка, а не фикс. Read-path отдаёт params без секретов (`filterEncryptedParams` removeIf — модератор подтвердил :212-223), клиент физически не может прислать секреты обратно → любая правка не-секретного параметра требует полного знания всех credentials. Это denial of functionality, а не security. Индустриальный эталон — write-only поля: Ansible Tower (`$encrypted$` = keep), Pulumi (секреты не перечитываются). Только B + checkValid.

**Олег:** Усиливаю с security-стороны: вариант A не просто неудобен — он *вреден*: заставляет клиента хранить и пересылать полный набор credentials при каждой мелкой правке → рост транзита секретов и поверхности утечки. Но B меняет семантику «replace whole map» для encrypted-ключей — она становится sticky. Контракт `@Operation` и javadoc обязаны быть переписаны явно, иначе следующая команда сломается об документацию.

**Дмитрий:** Реализация локальная, cambium не трогаем: 15+ consumer'ов `updateEntityFeaturerField` не ожидают sticky-семантики. Публичное API уже есть — `getFeaturerParams()` (:202, public) + тот же `instanceof FeaturerParamEncrypted`, что использует сам FeaturerService (:149). `checkValid` до `updateEntityFeaturerField`, `prepareForStore` идемпотентен → retained-значения безопасны.

**Игорь:** Согласен, но фиксирую: storage становится **первым** сервисом платформы, где params-update ≠ pure replace. Это осознанный divergence → обязательны javadoc + `@Operation` + follow-up тикет на cambium, иначе divergence рассинхронится молча. Merge-retention покрывает только declared-encrypted ключи; undeclared/stale hstore-ключи при replace по-прежнему теряются — приемлемо (они не валидируются и не используются), но пометить.

**Виктор:** Perf-цена нулевая: `getFeaturerParams` — in-memory Hashtable, `checkValid` — in-memory featurerMap + один `@Cacheable` findById. Ноль дополнительного SQL на горячем пути.

**Тимур:** DB-стороны нет — hstore целиком переписывается в обоих вариантах. Не возражаю.

**→ Консенсус Т1:** вариант B (merge-retention declared-encrypted ключей) + `checkValid`, локально в `StorageService.updateStorages`; контракт `@Operation` переписан; follow-up на cambium `updateEntityFeaturerField`.

**Т2 — severity storager-примитивов:**

**Олег:** Настаиваю: `baseLocalPath`/`s3Uri`/`fileSizeLimit` — не domain-config, а node-config, протащенный через domain-API, и `STORAGE_MANAGE` по умолчанию выдан группе Domain admin. Если domain admin = сторона клиента (SaaS) — это BLOCKER.

**Марина:** Steel-man Олега: даже в enterprise-модели грант идёт *каждому* домену; в multi-domain инсталляции домены заводятся под подразделения — не все domain admin'ы «платформа». Steel-man против Олега: список Storager'ов фиксированный (3 штуки в featurerMap), примитивы уже в проде через TWINS-424 (attachments работают на тех же storager'ах) — PR не создаёт модель угроз, а добавляет API к существующей.

**Игорь:** Эталон TWINS-942 — тот же грант той же группе; платформа консистентно считает Domain admin привилегированной ролью с правом инфраструктурных конфигов домена. Менять trust model в этом PR = scope creep. Но вопрос законный → явный вопрос владельцу + follow-up на `extraParamsValidation`-хуки (path jail для `baseLocalPath`, scheme allowlist для `s3Uri`, floor для `fileSizeLimit`).

**Дмитрий:** Хуки технически дёшевы — `extraParamsValidation` штатно вызывается в checkValid (FeaturerService.java:376). Не моя зона, следую за фиксацией.

**→ Раскол сохраняется по severity:** Олег — must-fix для SaaS; большинство — follow-up при enterprise trust model. Единодушно: хуки нужны в любом случае; блокировать ли мерж — решает владелец (вопрос Q1).

**Т3 — dual-emit alias vs FE-чек:**

**Игорь:** Алиас — 3 строки, ноль координации, совместимость гарантирована.

**Марина:** Deprecated-поля не умирают — алиас = два имени в контракте навсегда. DTO молодой (2,5 недели в main), handoff TWINS-942 уже под новое имя. Дешевле один чек с FE. Но если FE уже потребляет `storageFeaturerId` — только dual-emit, без споров.

**→ Консенсус Т3:** must-fix = подтверждение статуса FE (вопрос Q2 владельцу); код-фолбэк = dual-emit на 1 релиз.

**Т4 — тривиальный пакет:**

**Дмитрий:** `@NotNull` на description — модератор подтвердил DDL `varchar not null` (V1.3.159.03:7). Одна строка против 500 и падения всего батча.

**Виктор:** `@Size(max = 50)` на batch create/update + search-листы. Прецеденты платформы названы. 50, не 100 — консистентность с прецедентами важнее локального оптимума.

**Олег:** Поддерживаю 50 (мои 100 были ориентиром, не требованием).

**Марина:** + `@Valid` на StorageSearchController — в count есть, в search нет.

**Дмитрий:** Возражение: эталонный ResourceSearchController (TWINS-942) тоже без `@Valid` — менять = divergence от шаблона.

**Марина:** Divergence в сторону валидации — не регрессия, но признаю: приоритет низкий → follow-up.

**→ Консенсус Т4:** `@NotNull` + `@Size(max = 50)` — must-fix (тривиальные, до мержа); `@Valid` на search — follow-up.

### Статус разногласий (итог Навигатора)
- **Консенсус достигнут:** Т1 (merge-retention + checkValid локально), Т3 (FE-чек, фолбэк dual-emit), Т4 (тривиальный пакет до мержа).
- **Раскол сохраняется:** Т2 severity — Олег «must-fix для SaaS» vs большинство «follow-up при enterprise trust model»; решение за владельцем.
- **Новые вопросы:** спурные UPDATE'ы от недетерминированного шифрования retained-ключей (Дмитрий ⚠️ — вынесен в Раунд 3).

---

## Раунд 3 — Углубление

### Фокус
1. Code-level скетч фикса Т1 (рекомендация должна быть конкретной).
2. Открытые пункты Раунда 1–2: spurious encryption updates; equals/hashCode; default sort.
3. Секвенирование: что в этой ветке, что в follow-up.

### Дискуссия

**Дмитрий** (скетч фикса, `StorageService.updateStorages`, перед `updateEntityFeaturerField`):

```java
HashMap<String, String> updateParams = update.getStoragerParams();
if (updateParams != null && !updateParams.isEmpty()) {
    updateParams = new HashMap<>(updateParams);
    // Merge-retention: the read path strips encrypted params (FeaturerService.filterEncryptedParams),
    // so a client echo-back can never contain them. Absent declared-encrypted keys retain their
    // current stored values instead of being wiped by the whole-map replace.
    for (var entry : featurerService.getFeaturerParams(entity.getStoragerFeaturerId()).entrySet()) {
        if (entry.getValue() instanceof FeaturerParamEncrypted && !updateParams.containsKey(entry.getKey())) {
            String currentValue = entity.getStoragerParams().get(entry.getKey());
            if (currentValue != null)
                updateParams.put(entry.getKey(), currentValue);
        }
    }
    // updateEntityFeaturerField skips checkValid on params-only updates — enforce it here so
    // a map missing required params fails with 400 instead of killing the storage at runtime
    featurerService.checkValid(entity.getStoragerFeaturerId(), updateParams, Storager.class);
}
updateEntityFeaturerField(entity, null, updateParams, /* ... unchanged ... */);
```

**Виктор:** Ноль дополнительного SQL подтверждаю — все lookups in-memory/`@Cacheable`. Годится.

**Олег:** Retained-значения берутся из entity (уже зашифрованы) → секреты не транзитируют по сети и не требуются клиенту. Идемпотентность `prepareForStore` закрывает двойное шифрование. Security-сторона чистая.

**Дмитрий** (по своему ⚠️): если шифрование недетерминировано (random IV), retained-ключ после повторного `prepareForStore` *может* получить новый ciphertext → `changesHelper.isChanged` → спурный UPDATE + `updated_at`. Проверка EncryptionConfig не выполнена. **Панель:** функционально безвредно (значение после decrypt то же), шум low-impact → verify в follow-up, не блокер.

**Игорь** (секвенирование):
- **В этой ветке до мержа (must-fix):** фикс Т1 (merge + checkValid) + переписанный `@Operation`-контракт (sticky-secrets: «non-secret keys — full replace; absent encrypted keys — retained») + `@NotNull` description + `@Size(max = 50)` + FE-подтверждение ренейма (владелец).
- **Follow-up тикеты (приоритизировано):**
  1. cambium: `updateEntityFeaturerField` — checkValid/merge-retention для params-only updates (15+ сервисов с той же дырой).
  2. `extraParamsValidation`-хуки Storager'ов (после ответа на trust-model вопрос).
  3. `PermissionGroupingRqDTOv1` → `GroupRqDTOv1`.
  4. Docs: `api_starter.md:61`, `dto_code_convention.md:319` — убрать обучение старому паттерну.
  5. Gate-test на уникальность SystemIds/permission слотов между ветками.
  6. equals/hashCode гайд для DTO; комментарий к `@RelatedObject(name = "storageFeaturer")`; redundant setter в `StorageRestDTOMapper.map`.
  7. Framework: discarded `findById().get()` в checkValid.
  8. Verify EncryptionConfig (spurious updates); дефолтная сортировка picker'а.
  9. `@ProtectedBy` на DETAILED; аудит смены storage-конфигурации; strict unknown-keys; `@Valid` на search (вместе с эталоном).

**Марина** (финальный контраргумент, обязанность критика): «Панель сфокусировалась на update-path, но симметрично в CREATE секреты идут открытым JSON в request body — логирование тел запросов?» → **Олег:** response-пути проверены чистыми; request-body логирование на этих контроллерах не обнаружено; это платформенный вопрос за пределами PR. **Принято:** зафиксированный платформенный риск, не блокер PR.

### Статус
Все вопросы закрыты или секвенированы. Открытыми остаются только два вопроса владельцу (Q1 trust model, Q2 FE-статус) — они вне компетенции панели.

---

## Quality Gates ✓

- [x] Все эксперты высказались (6/6 в Раунде 1, все — в Раундах 2-3)
- [x] Марина нашла контраргументы: BLOCKER update-path; steel-man обеих сторон в Т2; финальный контраргумент про create-path транзит секретов
- [x] Антипаттерны проверены каждым экспертом (silent validation skip, breaking change, platform primitives via domain API, 500-instead-of-400, unbounded batch, N+1, docs drift и др.)
- [x] Рекомендации конкретные: file:line, сигнатуры, code-level скетч фикса
- [x] Риски с mitigation strategies (таблица ниже)
- [x] Источники с URL: 3 ключевых + исследования субагентов Раунда 1
- [x] Разногласия документированы (Т2; Дмитрий ⚠️)

---

## Найденные проблемы в коде (секция код-ревью)

| # | Severity | Файл:строка | Проблема | Статус |
|---|----------|-------------|----------|--------|
| P1 | **BLOCKER** | `StorageService.java:138-142` → `EntitySecureFindServiceImpl.java:463-495` | Params-only update без `checkValid`: read-path strip секретов (`FeaturerService.java:212-223`, removeIf) → echo-back → whole-map replace затирает required encrypted params → runtime 500 (`extractProperties` INCORRECT_CONFIGURATION, :325-336) на файловых операциях. **4 независимых подтверждения** | Must-fix #1 (скетч Раунда 3) |
| P2 | MAJOR | `StorageDTOv1.java` | Breaking JSON-ренейм `storageFeaturerId`→`storagerFeaturerId` в shipped DTO (main с 2026-11-16, теги v1.4.391+) | Must-fix #2: FE-чек (Q2) или dual-emit |
| P3 | MAJOR | Storager featurers + грант STORAGE_MANAGE | Платформенные примитивы через domain API: `baseLocalPath` (FS-write), `s3Uri` (SSRF), `fileSizeLimit=-1` (disk DoS) | Вопрос владельцу (Q1); follow-up — `extraParamsValidation` |
| P4 | MAJOR | `StorageCreateDTOv1.java:15-16` vs DDL `V1.3.159.03:7` | `description` без `@NotNull`, колонка NOT NULL → 500 вместо 400, падает весь батч | Must-fix #3 (1 строка) |
| P5 | MINOR | `StorageCreateRqDTOv1.java:19`, `StorageUpdateRqDTOv1.java:19`, search lists | Без `@Size` — unbounded batch (прецедент платформы: `@Size(max = 50)`) | Must-fix #4 (2 строки) |
| P6 | MINOR | `StorageSearchController` (search) | Без `@Valid` (в count есть); эталон ResourceSearchController тоже без | Follow-up |
| P7 | MINOR | новые DTO | equals/hashCode drift (`callSuper` неединообразно) | Follow-up (гайд) |
| P8 | MINOR | `StorageRestDTOMapper.map` | Redundant `setStoragerFeaturerId` | Follow-up |
| P9 | MINOR | `FeaturerService.java:377` | Discarded `findById().get()` — лишний SELECT | Framework follow-up |
| P10 | MINOR | Storage search defaults | Дефолтная сортировка `createdAt ASC` сомнительна для picker UX | Follow-up |
| P11 | MINOR | `PermissionGroupingRqDTOv1` | Outlier новой базы `GroupRqDTOv1` без обоснования | Follow-up |
| P12 | MINOR | `docs/flow/api_create_flow.md:61`, `docs/conventions/dto_code_convention.md:319` | Docs учат старому паттерну (дублирование sort/sortDirection) | Follow-up |
| P13 | MINOR | миграция (комментарий namespace) | Комментарий про `TWINS-942:<KEY>` правдив (побитово проверено Тимуром), но cross-ticket namespace требует PR-note | PR-note |
| P14 | INFO | DETAILED mode / undeclared keys / audit / slot allocation / bigint vs integer / тесты | См. позиции Раунда 1 | Follow-up / platform |

---

## Синтез

### Ключевые выводы
1. **Ветка мержабельна после 4 must-fix правок.** Вердикты: 2× MERGE (Тимур, Виктор), 4× MERGE WITH MUST-FIX (Марина, Олег, Игорь, Дмитрий). 6/6 — за мерж после фиксов.
2. **Главный дефект (P1) подтверждён 4 независимыми экспертами** и трассирован модератором до конкретных строк. Фикс согласован: merge-retention declared-encrypted ключей + `checkValid`, локально в `updateStorages` (скетч Раунда 3), без правок cambium в этом PR.
3. **Дыра платформенная, а не локальная:** `updateEntityFeaturerField` не валидирует params-only updates в 15+ сервисах; storage — первый, где секреты обязательны для runtime. Follow-up на cambium обязателен, иначе осознанный divergence забудется.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|-------------|-----------|-------------|------------------|
| 1 | Merge-retention + `checkValid` в `updateStorages` (скетч Раунда 3) + переписать `@Operation`-контракт (sticky-secrets) | Критический (must-fix) | P1: runtime-деградация storage после штатного edit; 4 независимых подтверждения | Марина, Олег, Игорь, Дмитрий, Виктор (perf-OK) |
| 2 | Подтвердить у FE статус `storageFeaturerId`; если потребляется — dual-emit alias на 1 релиз | Критический (блокирует мерж до ответа, код-фолбэк 3 строки) | P2: breaking change в shipped DTO | Марина, Игорь |
| 3 | `@NotNull` на `StorageCreateDTOv1.description` | Высокий (must-fix, тривиальный) | P4: 500 вместо 400 + batch fail | Дмитрий |
| 4 | `@Size(max = 50)` на batch create/update + search lists | Высокий (must-fix, тривиальный) | P5: прецеденты Tier/Permission/DataList; защита от unbounded JSON | Виктор, Олег |
| 5 | Ответ владельца на trust-model вопрос (Q1); при SaaS — `extraParamsValidation`-хуки до мержа | Средний (блокирует при ответе «SaaS») | P3: node-level примитивы через domain API | Олег |
| 6 | Follow-up тикет: cambium `updateEntityFeaturerField` (checkValid/retention для 15+ сервисов) | Средний | Платформенная дыра, divergence | Игорь, Дмитрий |
| 7 | Follow-up пакет (9 пунктов из Раунда 3) | Низкий | P6–P14 | Все |

### Риски и открытые вопросы

| Риск | Вероятность | Влияние | Mitigation | Владелец |
|------|------------|---------|------------|----------|
| Wipe секретов через update (до фикса P1) | Высокая | Storage мёртв в runtime, 500 на файловых операциях | Must-fix #1 | Dev |
| FE сломан ренеймом | Средняя | Storage-UI падает/пустеет | Must-fix #2 (чек) / dual-emit | Dev + FE |
| Domain admin злоупотребляет storager-примитивами | Зависит от trust model | Компрометация ноды (SSRF, FS-write, disk DoS) | Q1 + `extraParamsValidation`-хуки | Platform owner |
| Спурные UPDATE'ы от недетерминированного шифрования | Низкая | Шум в `updated_at` | Verify EncryptionConfig (follow-up) | Dev |
| Коллизия слота 0063 между ветками | Низкая | Тихое перезаписывание permission | Gate-test на слоты (follow-up) | QA/DevOps |
| Request-body логирование секретов (create-path) | Низкая | Утечка в логи | Платформенный аудит логирования (вне PR) | Platform |

### Инсайты
1. `filterEncryptedParams` **удаляет** ключи, а не маскирует — именно это создаёт echo-back ловушку; при этом *недекларированные* hstore-ключи утекают в ответ открытым текстом (Олег).
2. Редкое полное DB-благословение: миграция проверена на живой БД побитово (uuid v5), слот свободен, идемпотентность и триггерная материализация подтверждены.
3. TS-генератор (JavaParser) прозрачен для DTO-наследования → база `GroupRqDTOv1` бесплатна для FE; риск allOf только для внешних openapi.json-потребителей.
4. JDBC-батчинг реален (reWriteBatchedInserts + UUID в `@PrePersist`), N+1 нет — редкий diff, где perf-проверка прошла без единого must-fix.
5. Tech-debt баланс положительный: база `GroupRqDTOv1` убирает ~370 строк дублей — при устранении 2 majors diff гасит больше долга, чем берёт (Игорь).

### Нерешённые разногласия
1. **Т2 severity:** Олег — must-fix/BLOCKER при SaaS-модели («node-level примитивы не могут отдаваться customer-side админу»); большинство — follow-up при enterprise trust model («платформа консистентно доверяет Domain admin, прецедент TWINS-942/RESOURCE»). Решение за владельцем.
2. **Спурные UPDATE'ы (Дмитрий ⚠️):** гипотеза не подтверждена (нужна проверка EncryptionConfig); панель приняла как low-impact шум, не блокер.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** MERGE WITH MUST-FIX. Блокер был реальным и неприятным; согласованный merge-retention + checkValid закрывает его правильно (не костылём reject-400, который сделал бы API неюзабельным). FE-чек по ренейму обязателен до мержа — контракт дороже кода.
- **Тимур «Индекс»:** MERGE. Миграция эталонная: детерминированные id, идемпотентность, побитовая верификация. Индексы не нужны до ~10k строк/домен — не блокируйте мерж косметикой.
- **Олег «Замок»:** MERGE WITH MUST-FIX. Params-gap закрыт согласованным фиксом; секреты перестают транзитировать при правках — это security-win. Настаиваю на явном ответе по trust model: если domain admin — клиентская роль, P3 становится блокером.
- **Игорь «Телескоп»:** MERGE WITH MUST-FIX. Diff архитектурно здоровый (база GroupRqDTOv1, батчи, консистентные мапперы). Главное — не потерять follow-up на cambium: локальный фикс без платформенного тикета = забытый divergence.
- **Виктор «Секундомер»:** MERGE. Query-бюджеты и батчинг подтверждены замерами, фикс merge-retention добавляет ноль SQL. `@Size(max = 50)` — по платформенному прецеденту, не по вкусу.
- **Дмитрий «Бин»:** MERGE WITH MUST-FIX. Четвёртое независимое подтверждение P1 говорит о системности дыры — хорошо, что ловим её здесь, а не в проде. `@NotNull` и `@Size` — одна строка каждый, не торгуйтесь.

---

## Итоговый вердикт панели

**MERGE WITH MUST-FIX.** До мержа: (1) merge-retention + checkValid в `updateStorages` + переписанный `@Operation`; (2) FE-подтверждение ренейма (или dual-emit); (3) `@NotNull` description; (4) `@Size(max = 50)`. Два вопроса владельцу: Q1 (trust model domain admin) — определяет, не становится ли P3 блокером; Q2 (FE-статус) — определяет форму must-fix #2.

### Вопросы владельцу
- **Q1:** Domain admin в целевых инсталляциях — сторона клиента (SaaS) или оператор платформы (enterprise)?
- **Q2:** FE уже потребляет поле `storageFeaturerId` из `StorageDTOv1` (main, 2,5 недели), или handoff TWINS-942 ещё не реализован?

---

## Источники
1. https://docs.ansible.com/ansible-tower/3.6.6/html/administration/secret_handling.html
2. https://docs.ansible.com/projects/awx/en/24.6.1/administration/secret_handling.html
3. https://www.pulumi.com/docs/iac/concepts/secrets/
4. + источники субагентов Раунда 1 (по 2–4 на эксперта: JSON Schema allOf, PostgreSQL hstore/GIN, SSRF prevention, JDBC batching) — см. отчёты Раунда 1.

---

## Пост-ревью: статус must-fixes (2026-12-04, рабочее дерево, uncommitted)

| Must-fix | Статус | Детали |
|----------|--------|--------|
| #1 (P1) update-path params validation | **APPLIED** | **Поднято в базу по решению владельца (2026-12-05):** merge-retention реализован платформенно — новый `FeaturerService.retainAbsentEncryptedParams` (пара к `filterEncryptedParams`), вызов в базовом `EntitySecureFindServiceImpl.updateEntityFeaturerField` на ветке params-only update → латентный wipe-баг закрыт для всех 13+ consumer'ов; для featurer'ов без encrypted-параметров поведение байт-в-байт прежнее (retention возвращает исходную мапу). В `StorageService.updateStorages` локально остаётся только `checkValid` (retention идемпотентен — валидация и store видят одну merged-мапу). Контракт переписан в `@Operation` (StorageUpdateController) и javadoc. Дополнительно закрыт ⚠️ Дмитрия про спурные UPDATE'ы: `FeaturerParamEncrypted.prepareForStore` идемпотентен по префиксу `encrypted_` (FeaturerParamEncrypted.java:32) → retained-значения байт-в-байт неизменны. **Follow-up #6 (cambium тикет) сокращается** до вопроса о checkValid на params-only updates |
| #2 (P2) FE-координация ренейма | **OPEN** | Ждёт ответа владельца (Q2): потребляет ли FE `storageFeaturerId` |
| #3 (P4) `@NotNull` description | **APPLIED** | `StorageCreateDTOv1.description` — `@NotNull` + `requiredMode = REQUIRED` |
| #4 (P5) `@Size(max = 50)` | **APPLIED** | `StorageCreateRqDTOv1.storages`, `StorageUpdateRqDTOv1.storages`, 6 criteria-листов `StorageSearchDTOv1`. Плюс `@Valid` на `StorageSearchController.search` — единственный storage-контроллер без него (create/update/group/count имели); без него `@Size` не срабатывал бы |

**Пост-ревью находка:** закоммиченное состояние ветки (`1e7c7f0ff`) не компилировалось — `StorageSearch.java` импортировал несуществующий `org.twins.core.domain.DataTimeRange` (класс живёт в `org.cambium.common.date`, конвенция подтверждена 19 файлами). **FIXED** в рабочем дереве.

**Верификация:** `:twins-core:compileJava` — BUILD SUCCESSFUL.

---

*Протокол сгенерирован навыком «Экспертная панель»*
