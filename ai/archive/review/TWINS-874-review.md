# PR Review — TWINS-874 (expert-panel)

**Ветка:** `TWINS-874` → `main`
**Коммиты:** `e465e9c80` (new FieldTyperSingleValue) + `f786492ed` (small refactoring)
**Объём:** 32 файла, +873 / −625
**Дата ревью:** 2026-07-11
**Вердикт панели:** 🔴 **НЕ мержить в текущем (закоммиченном) виде** — ветка не компилируется. После коммита локального фикса → 🟡 **мержить с правками** (архитектурно рефакторинг одобрен единогласно).

---

## Состав панели

| Эксперт | Роль | Вердикт |
|---|---|---|
| Марина «Скальпель» | Критик / Devil's Advocate (ядро) | Мержить с правками |
| Игорь «Телескоп» | Системный аналитик (ядро) | Мержить с условными правками |
| Дмитрий «Бин» | Java/Spring | За мерж (1 средняя правка) |
| Тимур «Индекс» | БД / миграции | Условный approve |
| Виктор «Секундомер» | Производительность | За мерж, регрессий нет |
| Алексей «Навигатор» | Модератор | **Не мержить пока не закоммичен фикс компиляции** |

---

## TL;DR — топ-3 вывода

1. **🔴 BLOCKER (операционный):** Ветка как закоммичена **не компилируется**. `FieldTyperTimestamp.deserializeValue` в коммите — 2-arg, а `FieldTyperSingleValue` требует реализации **3-arg** abstract-метода. Фикс (3-arg) существует, но лежит в **незакоммиченных локальных правках** (`git status` показывает `M` на `FieldTyperTimestamp.java`). Без коммита этого фикса CI упадёт, мерж сломает main.
2. **🟠 Поведенческие дельты не закрыты тестами и не задокументированы.** Рефакторинг вводит новую точку расширения `onCleared` (3 стратегии: delete / nullify / substitute-default) и молчаливо меняет persisted-состояние для `clear` без существующей строки (особенно `FieldTyperBoolean` — нарушает собственный инвариант «boolean всегда имеет concrete value»). Тестов на `onCleared` для 4 из 5 переписанных типов нет.
3. **🟠 Mater-агрегаторы (1313/1352/1353/1355/1356) + on-the-fly Calc (1337/1338) меняют `decimalPlaces` 0→2** для полей без явного параметра в hstore. Миграция `V1.4.317.01` их сознательно не трогает, но комментарий миграции аргументирует это **неверно**. Для `FieldTyperCalcDivision` это меняет не отображение, а **результат вычисления** (dead-code fallback `? 10` → реальный scale 2). Нужно проверить прод-данные.

## TL;DR — топ-3 риска

1. **Не собирающийся main** при мерже как есть (см. BLOCKER выше).
2. ~~**Тихое изменение результатов агрегаций** для Mater-полей без явного `decimalPlaces`~~ — **нейтрализовано данными** (см. «Прод-проверка» ниже: в проде нет полей без явного `decimalPlaces`).
3. **Persisted-state инвариант Boolean** нарушен: `clear` без строки больше не создаёт строку со `defaultValue`, хотя комментарий в коде декларирует обратное. SQL-отчёты с `left join ... where tfb.id is null` начнут матчить больше строк.

## Прод-проверка (выполнено автором на проде, 2026-07-11)

Запрос покрытия `decimalPlaces` по интересующим FieldTyper'ам:

| featurer_id | тип | всего полей | с явным dp | без dp |
|---|---|---|---|---|
| 1317 | FieldTyperDecimal (input) | 24 | 24 | 0 |
| 1338 | FieldTyperCalcMultiplication (on-the-fly) | 2 | 2 | 0 |
| 1313/1337/1339/1350/1352/1353/1355/1356 | Mater/Calc/DecimalIncrement | **0** (отсутствуют в проде) | — | — |

**Выводы:**
- ✅ **Все** decimal-поля в проде имеют явный `decimalPlaces` в hstore → смена default `0→2` **ни на чём не сказывается**. Риск Mater decimalPlaces понижен с MAJOR до MINOR.
- ✅ `FieldTyperCalcDivision` (1337) в проде отсутствует → dead-code fallback `? 10` неактуален для прода.
- ⚠️ **Миграция V1.4.317 для 1317 — no-op на проде**: все 24 поля уже имеют явный `decimalPlaces`, WHERE `decimalPlaces IS NULL` не сматчит ни одной строки. Миграция валидна как страховка для будущих полей и stage/dev окружений, но на проде затронет **0 строк**.

---

## Контекст изменений

Рефакторинг иерархии `FieldTyper` (featurer-система расширения полей twin-классов):

1. **Новый `FieldTyperSingleValue<D,T,E,V,S,A>`** — abstract template-method base для single-value полей. Централизует persist-flow (create/update/clear), `detectValueChange`, history-контекст.
2. **Новый interface `FieldTyperNumeric extends FieldTyperScalable`** — поглощает numeric `@FeaturerParam` (min/max/step/separators/round) + default-методы `processAndFormatValue` / `deserializeValueBase` (перенесены 1-в-1 из старого `FieldTyperDecimalBase`).
3. `FieldTyperBoolean/Decimal/Simple/SimpleNonIndexed/Timestamp` → `extends FieldTyperSingleValue`.
4. `FieldTyperDecimalBase` → `implements FieldTyperNumeric`, оставлен только для Mater-иерархии (старые 5-arg/3-arg abstract hooks сохранены).
5. Удалён `FieldTyperBooleanV1` (влит в `FieldTyperBoolean @Featurer ID_1306`).
6. Удалены 5 фабрик `TwinService.createTwinFieldXxxEntity` → `static of()` в entity-классах.
7. Миграция `V1.4.317.01__TWINS-868_decimal_places_default.sql` — для featurer 1317/1350 без явного `decimalPlaces` ставит `0` (компенсация смены дефолта `0→2`).

---

## Раунд 1 — независимые позиции (summary)

### Виктор «Секундомер» (performance) — за мерж
- Регрессий производительности нет. Новый template-method добавляет 3–5 extra virtual calls, которые HotSpot C2 (JDK 21) девиртуализирует в monomorphic call sites — шум на фоне DB I/O.
- `processAndFormatValue` (replaceAll + Pattern.compile в цикле, до 5 компиляций Pattern на decimal-поле) — **noticeable**, но **pre-existing**: код перенесён из `FieldTyperDecimalBase` 1-в-1, не регрессия этого PR. Кандидат на отдельный ticket.
- `Kit.get` — O(1) LinkedHashMap. `extractProperties` — один раз за public serialize (не в цикле). Миграция одноразовая на справочник.

### Дмитрий «Бин» (Java/Spring) — за мерж с 1 средней правкой
- `FieldTyperSingleValue` (6 дженериков) — оправданный template-method; `V` unbounded — минорный smell.
- `@FeaturerParam` на interface — **корректно**: `FeaturerService` использует `Class.getFields()` (транзитивно по интерфейсам), кэш через `@Cacheable`. Паттерн уже применён в `FieldTyperScalable`.
- `FieldValue` contract: `UNDEFINED/PRESENT/CLEARED` взаимоисключающие → ветви serialize ортогональны.
- History-перенос корректен, **включая секреты**: `SimpleNonIndexed.createHistoryItem` НЕ передаёт newValue.
- **Средняя правка:** `FieldTyperDecimal.createTwinFieldEntity` инлайнит логику вместо `TwinFieldDecimalEntity.of()` — DRY, неконсистентно с 4 другими типами.

### Тимур «Индекс» (БД/миграции) — условный approve
- SQL-миграция технически грамотная: hstore-merge `||`, COALESCE на NULL, idempotency guard, фильтр по индексированному `field_typer_featurer_id`, HOT-update возможен (нет GIN/GiST на `field_typer_params`).
- Версионирование `V1.4.317.01` корректно, без коллизий (предыдущая `V1.4.316.02`).
- **(Средний) Неполное покрытие типов:** Mater + on-the-fly типы (1313/1337/1338/1339/1352/1353/1355/1356) через inheritance получили default 2 вместо 0. Особенно критично для **Division**: `5/2` было целочисленным → станет `2.50`.
- **Dead-code баг:** `FieldTyperCalcDivisionMater:36` / `FieldTyperCalcDivision:30` — fallback `scaleParam == null ? 10` становится мёртвым (extractProperties всегда подставит `"2"`), scale меняется **10→2**.
- Нет integration-теста миграции (Testcontainers). Нет undo (Flyway Community).

### Игорь «Телескоп» (аналитик) — мержить с условными правками
- Архитектурно рефакторинг **усиливает** систему: устранено 5-кратное дублирование persist-flow, numeric-логика приведена к одному источнику правды через interface (Bridge/Strategy). Никакого diamond-problem нет.
- **M1 (средний):** сдвиг read-back для Mater-агрегаторов. До рефакторинга `deserializeValueBase` (метод класса `DecimalBase`) разрешал `decimalPlaces` в **поле класса** (default 0), которое прятало одноимённое поле интерфейса `Scalable` (default 2). После — берётся из интерфейса (default 2). Read-back меняется `"99"` → `"99.00"` для полей без явного `decimalPlaces`. Миграция Mater'ы не трогает.
- History-семантика перенесена без потерь (включая секреты).
- Рекомендации: тест на Mater deserialize, комментарий в миграции про связь с `FeaturerTwins.ID_*`, убрать избыточное `implements FieldTyperScalable` с `FieldTyperCalcSumMater`.

### Марина «Скальпель» (критик) — мержить с правками
- **MAJOR-1:** cleared value без строки в БД — persisted-state дельта для `SimpleNonIndexed` и `Boolean`. Старый код безусловно делал `collector.add(e)` → null-row/default-row сохранялся. Новый код — no-op. Для **Boolean** это нарушает собственный инвариант «всегда concrete value».
- **MAJOR-2:** нет тестов на `onCleared` для 4 из 5 типов (только `FieldTyperTextFieldTest` покрывает `Simple.onCleared=nullify`).
- **MAJOR-3:** DRY-нарушение `FieldTyperDecimal.createTwinFieldEntity` (совпадает с Дмитрием).
- **MAJOR-4:** миграция не покрывает Mater'ы, поведение меняется 0→2 (совпадает с Игорем M1 и Тимуром).
- Архитектурно рефакторинг **хороший**: убирается недетерминированный конфликт `decimalPlaces`.

---

## Раунд 2 — столкновение и разрешение точек напряжения

### Точка 1: cleared-without-row — no-op или persisted-дельта?
- **Игорь/Дмитрий:** «safe no-op / допустимый сдвиг» (на уровне чтения маскируется phantom-логикой).
- **Марина:** «РЕАЛЬНАЯ persisted-state дельта» — старый код через `collector.add` безусловно планировал INSERT.
- **Разрешение Навигатора (данными):** Марина **права**. Проверено по минус-сторонам диффа:
  - Старый `FieldTyperSimpleNonIndexed.serializeValue` (дифф 1177–1183): `e = createTwinFieldNonIndexedEntity(...); twinChangesCollector.add(e);` — **безусловно**.
  - Старый `FieldTyperBoolean` → parent (дифф 254–256): `twinFieldBooleanEntity = createTwinFieldBooleanEntity(...); twinChangesCollector.add(...)` — **безусловно**.
  - Новый `FieldTyperSingleValue.serializeValue` (дифф 1257–1271): ветки `entity==null && isCleared()` нет → no-op.
  - **Вывод:** persisted-state дельта реальна для `SimpleNonIndexed` и `Boolean`. Для `Boolean` это дополнительно нарушает декларированный в комментарии инвариант. Требует сознательного решения: либо добавить явную ветку (создавать default-row), либо зафиксировать новое поведение в JavaDoc + тесте.

### Точка 2: Mater decimalPlaces 0→2 — реальный риск?
- **Независимо найден Игорем (M1), Тимуром (риск 1) и Мариной (MAJOR-4).** Дмитрий не опровергал (говорил о write-path).
- **Разрешение:** КОНСЕНСУС — реальный риск. До рефакторинга существовал **недетерминированный конфликт**: `FieldTyperCalcSumMater extends FieldTyperDecimalBase implements FieldTyperScalable` — оба родителя декларировали `decimalPlaces` (0 и 2), `Class.getFields()` даёт last-write-wins с недетерминированным порядком. Рефакторинг детерминирует на **2**.
- **Дополнительно Тимура (подтверждено Навигатором):** `FieldTyperCalcDivision.java:30` — `decimalPlaces.extract(...) == null ? 10 : ...` становится мёртвым кодом; scale деления меняется не в отображении, а в **результате**.
- **Открытый вопрос к автору:** есть ли в проде `twin_class_field` с `field_typer_featurer_id IN (1313,1337,1338,1339,1352,1353,1355,1356)` **без** явного `decimalPlaces` в hstore? SQL для проверки (Тимур):
  ```sql
  SELECT field_typer_featurer_id, COUNT(*)
  FROM twin_class_field
  WHERE field_typer_featurer_id IN (1313,1337,1338,1339,1352,1353,1355,1356)
    AND COALESCE(field_typer_params, ''::hstore) -> 'decimalPlaces' IS NULL
  GROUP BY 1;
  ```
  Если count > 0 — миграцию нужно расширить (бизнес-решение: 0 или 2).

### Точка 3: DRY FieldTyperDecimal.createTwinFieldEntity
- **Консенсус Дмитрий + Марина.** 1-минутный fix: заменить инлайн на `TwinFieldDecimalEntity.of(twin, twinClassField)`.

---

## Раунд 3 — ad-hoc проверка Навигатора (критическая находка)

В ходе сведения позиций Навигатор обнаружил **операционный BLOCKER**, пропущенный всеми субагентами (они анализировали коммит, но не состояние working tree):

**`git status` показывает `M` на `FieldTyperTimestamp.java`** — локальная незакоммиченная правка. Сравнение коммит vs working tree:

```diff
-    protected FieldValueDate deserializeValue(Properties properties, TwinField twinField) throws ServiceException {
-        var twinFieldEntity = resolveTwinFieldEntity(twinField.getTwin(), twinField.getTwinClassField());
+    protected FieldValueDate deserializeValue(Properties properties, TwinField twinField, TwinFieldTimestampEntity twinFieldEntity) throws ServiceException {
```

`FieldTyperSingleValue` объявляет `protected abstract T deserializeValue(Properties, TwinField, E)` (3-arg). В **коммите** `FieldTyperTimestamp` переопределяет только concrete 2-arg версию и **не реализует** 3-arg abstract, при этом не помечен `abstract` → **ветка в закоммиченном виде не компилируется**. Фикс (3-arg) держится в локальных правках автора.

> ℹ️ Марина сообщила о «кириллице `public ерай class`» в строке 37 — это **артефакт её инструмента чтения** (тот же эффект был у Дмитрия). Навигатор проверил `xxd`: строка 37 чистая (`public class FieldTyperTimestamp extends FieldTyperSingleValue<`). Реальная проблема — сигнатура `deserializeValue`, не кодировка.

**Действие:** обязательно закоммитить локальную правку `FieldTyperTimestamp.java` (и прогнать `./gradlew build`) **до** создания PR/мержа.

---

## Quality Gates

- [x] Все 5 экспертов высказались
- [x] Марина нашла ≥1 контраргумент (4 MAJOR)
- [x] Каждый эксперт использовал antipatterns
- [x] Рекомендации конкретные (SQL, file:line, имена методов)
- [x] Риски имеют mitigation (dry-run SQL, rollback SQL, тесты)
- [x] ≥2 веб-источника с URL
- [x] Разногласия документированы (точка 1 — разрешена данными)

---

## Итоговые рекомендации (по приоритету)

### 🔴 BLOCKER — обязательно до мержа
1. **Закоммитить локальную правку `FieldTyperTimestamp.java`** (3-arg `deserializeValue`) — без неё ветка не собирается. Прогнать `./gradlew :core:compileJava` / `./gradlew build`.
2. **Проверить, нет ли других незакоммиченных правок**, относящихся к TWINS-874: `git status` + `git diff` по всему `featurer/fieldtyper/`. В диффе PR должны войти **только** закоммиченные изменения.

### 🟠 MAJOR — до мержа (или обоснованный accept + fast-follow)
3. **Mater decimalPlaces 0→2:** прогнать SQL Тима (выше) на stage/проде. Если есть строки без явного `decimalPlaces` — расширить миграцию на `1313,1337,1338,1339,1352,1353,1355,1356` (значение 0 или 2 — бизнес-решение). Либо получить явное подтверждение автора «сознательно меняем».
4. **`FieldTyperCalcDivision`/`CalcDivisionMater` dead-code:** удалить мёртвый fallback `scaleParam == null ? 10 : ...` (extractProperties теперь всегда вернёт default `2`) — иначе будущий читатель подумает, что scale=10 возможен. Заодно зафиксировать scale=2 как намеренное решение.
5. **Тесты на `onCleared`** для `FieldTyperBoolean` (substitute default), `FieldTyperDecimal` (delete), `FieldTyperTimestamp` (delete), `FieldTyperSimpleNonIndexed` (nullify). Минимум 2 кейса на каждый: cleared-with-existing-row + cleared-without-row.
6. **cleared-without-row для Boolean:** принять сознательное решение. Вариант A — добавить явную ветку в `FieldTyperSingleValue.serializeValue` (`entity==null && isCleared()` → создать default-row для Boolean-семантики). Вариант B — зафиксировать no-op как новое поведение в JavaDoc + тесте (и обновить комментарий про «concrete value», т.к. он перестаёт быть точным на persist-уровне).

### 🟡 MINOR — fast-follow (не блокируют)
7. **DRY:** `FieldTyperDecimal.createTwinFieldEntity` → `TwinFieldDecimalEntity.of(twin, twinClassField)` (совпадает у Дмитрия и Марины — 1-минутный fix, лучше в этом PR).
8. **Миграция — комментарии:** исправить фактически неверное утверждение про «Mater scaleAndRound already used default 2» (до рефакторинга они наследовали 0 через `FieldTyperDecimalBase`). Указать связь с `FeaturerTwins.ID_1317/ID_1350`.
9. **Integration-тест миграции** (Testcontainers): создать `twin_class_field` с featurer_id ∈ {1317,1350} и NULL params → применить Flyway → assert `decimalPlaces=>'0'` появился, а явный `=>'3'` не перезаписался.
10. **Rollback SQL** приложить к PR-description: `UPDATE twin_class_field SET field_typer_params = delete(field_typer_params, 'decimalPlaces') WHERE field_typer_featurer_id IN (1317, 1350);`
11. **Убрать избыточное** `implements FieldTyperScalable` с `FieldTyperCalcSumMater` (уже получается через `DecimalBase → Numeric → Scalable`).
12. **Убрать мёртвый `@Slf4j`** с `FieldTyperDecimalIncrement` (field-hiding interface `log` из `FieldTyperNumeric`, в теле не используется).
13. **`@Deprecated defaultValue`** в `FieldTyperBoolean` активен в 4 местах — либо убрать `@Deprecated`, либо завести ticket на миграцию на `FieldInitializer`.
14. **`@RequiredArgsConstructor`** на `FieldTyperBoolean` бесполезна (нет final полей) — убрать.
15. **Performance (опционально, отдельный ticket):** в `FieldTyperNumeric.processAndFormatValue` заменить `replaceAll(Pattern.quote(...), ...)` на `String.replace(...)` (не компилирует regex) — десятки µs на decimal-поле при нулевом риске. Только после профиля.

---

## Источники

- [Shipilev — JVM Anatomy Quark #16: Megamorphic virtual calls](https://shipilev.net/jvm/anatomy-quarks/16-megamorphic-virtual-calls/)
- [Red Hat — Too Fast, Too Megamorphic](https://developers.redhat.com/articles/2023/09/29/how-we-solved-hotspot-performance-puzzle)
- [SO — String.replaceAll recompiles Pattern](https://stackoverflow.com/questions/6262397/string-replaceall-is-considerably-slower-than-doing-the-job-yourself)
- [nipafx.dev — Java Default Methods guide](https://nipafx.dev/java-default-methods-guide/)
- [SO — Deadly Diamond of Death in Java 8](https://stackoverflow.com/questions/48042711/deadly-diamond-of-death-in-java-8)
- [Baeldung — Retrieve Fields from a Java Class Using Reflection](https://www.baeldung.com/java-reflection-class-fields)
- [SO — Interface ambiguously inherited fields](https://stackoverflow.com/questions/17717163/interface-ambiguously-inherited-fields)
- [Refactoring.Guru — Template Method](https://refactoring.guru/design-patterns/template-method)
- [O'Reilly — Data-Driven Migration Antipattern](https://www.oreilly.com/library/view/microservices-antipatterns-and/9781492042716/ch01.html)
- [Crunchy Data — PostgreSQL HOT updates](https://www.crunchydata.com/blog/postgres-performance-boost-hot-updates-and-fill-factor)
- [SO — Idempotent migrations with Flyway](https://stackoverflow.com/questions/43850593/idempotent-migrations-when-using-flyway)
- [Redgate — Rollbacks, Undos and Undonts (Flyway)](https://www.red-gate.com/hub/product-learning/flyway/rollbacks-undos-and-undonts/)

---

## Ключевые файлы

- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperSingleValue.java` (новый, hot path, onCleared)
- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperNumeric.java` (новый interface)
- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperTimestamp.java` (**BLOCKER: незакоммиченный 3-arg фикс**)
- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperDecimal.java` (DRY: createTwinFieldEntity)
- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperBoolean.java` (onCleared инвариант)
- `core/src/main/java/org/twins/core/featurer/fieldtyper/FieldTyperCalcDivision.java` (dead-code fallback, scale 10→2)
- `core/src/main/resources/db/migration/V1.4.317.01__TWINS-868_decimal_places_default.sql` (покрытость типов)

---

*Сессия проведена через expert-panel skill. Протокол Раундов 1–3 + синтез. Навигатор — основной контекст.*
