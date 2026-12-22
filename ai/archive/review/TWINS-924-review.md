# Expert-Panel Review: ветка TWINS-924 → main

**Дата:** 2026-09-16
**Метод:** экспертная панель (5 экспертов: Раунд 1 — независимые субагенты параллельно; Раунды 2–3 — столкновение и арбитражи в общем контексте; спорные claims верифицированы по коду модератором)
**Ветка:** TWINS-924, 4 коммита, base = HEAD main (f0e752e05), fast-forward候选. Дифф: 56 файлов, +686/−738.
**Тема:** «simplify handling of linked twin entities by removing TwinLinkEntity dependency» — parse/materialize split (FieldValueReference), фичуреры уходят от TwinLinkEntity к far twins в FieldValueLink, 1 SQL-миграция в backlog.

---

## ВЕРДИКТ: 🛑 НЕ МЕРЖИТЬ СЕЙЧАС — 2 BLOCKER'а. После фиксов — мержить (архитектура одобрена единогласно).

### Условия мержа (по приоритету)

1. **[BLOCKER-1] Починить batch-create с temporalId** (4 независимых подтверждения)
2. **[BLOCKER-2] Починить NPE в `FieldLookuper.getValueFromOutputLinks`**
3. **[MAJOR] Явное решение по skip→throw и size>1→throw в филлерах** (документировать или вернуть skip; аудит прод-конфигураций филлера 2343)
4. **[MAJOR] Задокументировать контракт-изменение:** create с link/user/classList-полем теперь требует READ-доступ и существование ссылаемых сущностей (`ifDeniedThrows`/`ifMissedThrows`)
5. **[MAJOR] FieldValueText-UUID fallback** удалён из кондиционера/мультиплаера — конфиги с текстовым полем-указателем молча перестают срабатывать
6. **[MAJOR] Миграция:** переписать ложный комментарий, указать rollback-путь, подтвердить модель деплоя
7. **[Условие] Прямые unit-тесты на `parseFieldValue`/`materializeFieldValues`** (null / empty / nullify-marker / absent-id / группы)

---

## Состав панели

| Эксперт | Роль | Вердикт |
|---|---|---|
| Марина «Скальпель» | Критик / Devil's Advocate, pre-mortem | Не мержить (2 BLOCKER) |
| Игорь «Телескоп» | Системный аналитик, зависимости/ATAM | Мержить после фиксов |
| Дмитрий «Бин» | Java/Spring, correctness/N+1/контракты | Не мержить (2 BLOCKER) |
| Тимур «Индекс» | DBA, миграции/индексы | Мержить с условиями (data-часть) |
| Виктор «Секундомер» | Performance, query-count | Мержить после фикса BLOCKER |

Модератор: Алексей «Навигатор». Верификация спорных claims по коду — модератором (все ключевые трассы подтверждены чтением кода, не только мнениями).

---

## BLOCKER'ы

### BLOCKER-1: Batch-create с temporalId в link-поле падает до персиста

**Трасса (верифицирована):**
1. `TwinCreateRqRestDTOReverseMapper.beforeCollectionConversion` → `validateTemporalIdReferencesAndReplace:154–161` — `temporalId:X` в `dto.getFields()` заменяется на свежесгенерированный UUID (`UuidUtils.generate()`) **несохранённого** твина батча;
2. `map():51` — `twinFieldValueRestDTOReverseMapperV2.parse(...)` — parse-only, link-тип → `FieldValueReference` с этим UUID;
3. `afterCollectionConversion:113–122` → `twinService.materializeFieldValues(fieldGroups)` → `loadReferences` → `findEntitiesSafe(twinIds)` c `ListFindMode.ifMissedThrows` (EntitySecureFindServiceImpl.java:261) → твин ещё не в БД → **ServiceException → весь батч падает**.

На main работало: stab-сущности без похода в БД + топосортировка `extractDependencies` (TwinService.java:2536–2557) создавала ссылаемый twin первым. Стальной контраргумент «это intentional запрет self-refs» отвергнут: резолв temporalId в полях — сознательная фича (validateTemporalIdReferencesAndReplace), новый код гарантирует ей падение.

**Тест не покрывает:** `TwinCreateRqRestDTOReverseMapperTemporalTest` — Mockito-юнит: `TwinFieldValueRestDTOReverseMapperV2` замокан (строка 39), `TwinService` не инжектится — материализация не исполняется ни разу.

**Фикс (Дмитрий):** в `afterCollectionConversion` передать в `materializeFieldValues` множество id новых твинов батча; для них строить `FieldValueLink` со стаб-сущностями (задокументированное исключение из инварианта, как на main), остальное грузить как сейчас. Альтернатива — материализовать после стадии persist/staging. Плюс интеграционный тест «batch create + temporalId в link-поле».

### BLOCKER-2: NPE в `FieldLookuper.getValueFromOutputLinks` на незакоммиченных links

`FieldLookuper.java:59`: `matchedLinks.stream().map(TwinLinkEntity::getDstTwin)` — но `TwinLinkEntity.dstTwin` — **@Transient** (TwinLinkEntity.java:74–75), заполняется только явным `loadDstTwin`. Источники ставят только id:
- `TwinLinkAddTemporalRestDTOReverseMapper.map:36–44` (REST `links[]` → только `setDstTwinId`);
- `FillerForwardLinkFromContextFieldDstTwinHead` (только id).

→ items = [null] → NPE уже в `FieldValueCollection.setItems:48` (`UuidUtils.hasNullifyMarker(collection, TwinEntity::getId)` → `apply(null)`) либо ниже по течению (`dstTwin.getAssignerUser()` в FillerBasicsAssigneeFromOutputTwinFieldLink:37–39). Нарушен собственный инвариант ветки «items несут только загруженные far twins» (FieldValueCollection.java:13–17).

**Фикс (Дмитрий):** перед `setItems` вызвать `twinLinkService.loadDstTwin(matchedLinks)` (bulk, короткозамыкается на уже загруженных) — плюс тест фабрики на незакоммиченных output-links.

---

## MAJOR-находки

| #       | file:line | Проблема | Решение |
|---------|---|---|---|
| M1      | `FillerForwardLinkToTwinFoundByHeadAndContextFieldLinkDst:48`, `...DstLinkDst:44`; `FillerBasicsAssigneeFromOutputTwinFieldLink` | **skip→throw**: пустое link-поле раньше скипало шаг (base-класс до сих пор хранит мёртвую null-ветку, `FillerForwardLinkToTwinFoundByHeadAndLinkDstBase:85–88`), теперь `getSingleLinkedTwinSafe` бросает `FACTORY_PIPELINE_STEP_ERROR`; **size>1 → throw** (было last-wins) | Либо осознанно принять (PR-описание + аудит `twin_factory_pipeline_step` филлера 2343 и link-филлеров на проде ДО деплоя), либо вернуть skip через non-safe вариант. Мёртвую null-ветку базы убрать |
| M2      | `TwinService.loadReferences` → `findEntitiesSafe` | **Смена контракта create без версии API**: link/user/classList-поля теперь требуют существование (`ifMissedThrows`) и READ-доступ (`ifDeniedThrows`) на ссылаемые сущности; раньше — стаб без проверок | Осознанное решение: hardening (fail-fast, валидация) — оформить в release notes; либо смягчить до `loadUnsafe` + проверка на serialize |
| M3 (ок) | `ConditionerTwinExistsByTwinLinkAndFieldEqualsBase:196–200`, `MultiplierIsolatedTwinsByHeadLinkAndFieldEquals` | **FieldValueText-UUID fallback удалён**: dst задавался текстовым полем с UUID — конфиги молча перестают срабатывать (null → скип/другая ветка) | Аудит прод-конфигураций на текстовые поля-указатели; либо вернуть ветку через `hasValue`, либо warn-лог |
| M4      | `migration_backlog/V1.4.xx.04__TWINS-920_remove_linkid_param_from_filler_2343.sql` | Тимур: **технически безупречна** (идемпотентна, guard `? 'linkId'`, индекс `filler_featurer_id` есть — init.sql:5916, AFTER-триггеры не сработают, блокировки копеечные; новых индексов под новые запросы не нужно — всё PK-lookup), **но**: комментарий обосновывает миграцию «wrong parameter count», что опровергается `FeaturerService.extractProperties:287–293` (лишние hstore-ключи молча игнорируются) — миграция функционально НЕобязательма; деструктивна (UUID linkId безвозвратно), rollback не задокументирован; при blue-green — старый код + мигрированная БД = filler 2343 падает на `missing a link[null]` | Переписать комментарий («cleanup of obsolete param; runtime-safe without it»); указать rollback (восстановление из снапшота); при Flyway-at-startup окна нет — подтвердить модель деплоя; NIT: переименовать TWINS-920→924, пока в backlog |

---

## MINOR / NIT

| Серьёзность | file:line | Проблема | Фикс |
|---|---|---|---|
| MINOR | `TwinFieldValueRestDTOReverseMapperV2.afterCollectionConversion:55–60` | `instanceof List` молча скипает материализацию для не-List коллекций → утечка `FieldValueReference` потребителю | Override `convertMap` → throw NOT_IMPLEMENTED (fail fast) |
| MINOR | `TwinCreateRqRestDTOReverseMapper.convert:79`, `TwinFieldValueRestDTOReverseMapperV2.convert:38–40` | `convertCollection(List.of(src))` — NPE на `src == null`, база возвращала null | `if (src == null) return null;` |
| MINOR | `FillerFieldAsContextFieldHead:44`, `FillerFieldAsItemOutputLinkedTwinHead:42` | `loadHead` per-item: +1 запрос × N items фабрики (100 items ≈ +500 мс @5 мс RTT) | Bulk `loadHead` по всем items фазы (follow-up) |
| MINOR | `TwinService.setFieldValue` (удалённые ветки Single-типов) | Арбитраж: регрессии НЕТ (фабрика `createFieldValue`:1477–1505 падает throw для Single-типов и на main — ветки были мёртвым кодом), но `UNEXPECTED_SERVER_EXCEPTION("unknown fieldValue")` — невнятная ошибка, и защита от будущих расширений отсутствует | Защитный else-throw в `setFieldValue`; внятный message; при миграции Single-типов — расширить `REFERENCE_VALUE_TYPES` |
| MINOR | `TwinService.java:978–979` | Висячая `;` после рефакторинга | Удалить |
| MINOR | `FieldValueLink.getSingleLinkedTwinSafe` | Асимметрия: коллекция пустая → throw, LinkSingle пустой → null | Унифицировать контракт либо задокументировать |
| NIT | `CudUtils.java:14–21` (org.cambium.common.util) | Cambium-утилита импортирует `org.twins.core.domain.twinlink.TwinLinkCUD` — перевёрнутое направление зависимости слоёв | Перегрузку держать в twins-коде |
| NIT | имя миграции | TWINS-920 vs ветка TWINS-924 — инициатива TWINS-920, допустимо; лучше переименовать, пока в backlog | Rename |
| NIT | `FieldValueLink.copyValueTo` | Шаринг ссылок вместо клона — осознанно (FieldValueLinkTest:152 «shallow copy»), но мутация шарируемой TwinEntity видна всем держателям | Достаточно задокументировать (уже есть) |

---

## Опровергнутые claims (для протокола)

1. **«N+1 на read-пути» (Марина MAJOR, Дмитрий MAJOR) — ОПРОВЕРГНУТО Виктором + арбитраж модератора.** `git show main:` подтверждает: `loadTwinLinks` и на main bulk-грузит dstTwins (`findBySrcTwinIdIn` + `loadDstTwin(twinLinkEntityList)`); новый вызов в deserializeValue короткозамыкается в base `load` (EntitySecureFindServiceImpl.java:543); повторные резолвы — 0 SQL (request-кэш). **Дельта ветки на read = 0 запросов.** Pre-existing per-twin `loadTwinLinks` (~150 q на 50 твинов × 2 link-поля) существовал и на main — возможность оптимизации вне этого PR (batched `findBySrcTwinIdIn(all ids)` → ~3 q/страница).
2. **«Silent-drop Single-типов» (Игорь MAJOR, Виктор MAJOR) — ОПРОВЕРГНУТО Дмитрием + арбитраж модератора.** Фабрика падает throw до `setFieldValue`; удалённые ветки — мёртвый код; поведение vs main не изменилось.
3. **«Миграция обязательна для работы» (комментарий миграции) — ОПРОВЕРГНУТО Тимуром.** Лишние hstore-ключи игнорируются; миграция — косметическая чистка.

## Перфоманс-сводка (Виктор, верифицировано)

| Путь | до (main) | после (ветка) | Δ |
|---|---|---|---|
| GET-список 50 твинов × 2 link-поля | 150 q (pre-existing per-twin loadTwinLinks) | 150 q | **0** |
| TwinCreate batch 20 твинов (link+user поля) | 0 q (стабы, без проверок) | +2–3 q на батч | цена fail-fast валидации — честная сделка |
| Фабрика, fillers на link-полях | ~0 q | 0 q | wash |
| Фабрика, head-филлеры | 0 q | +1 q/item | MINOR, follow-up |

## Позитивные оценки панели (единогласно)

- Parse/materialize split — образцовый: один bulk-запрос на тип сущности на батч; `convert` маршрутизируется через `convertCollection` против N+1.
- `FieldValueReference` — грамотный transition-state: нет entity-аксессоров, fail-fast на `instanceof`, javadoc-контракт и план миграции FieldValueSelect.
- −6 дублей `extractTwinIdFromFieldValue`/`extractTwinFromFieldValue`, 20 call sites на единый идиом `getSingleLinkedTwinSafe`; `getItems().getFirst()` (NoSuchElementException) заменён внятными ServiceException.
- Инвариант «items = far twins» + единственная точка ре-материализации twin_link (FieldTyperLink.serializeValue) — реальное погашение долга TWINS-920 (strangler-fig, этап самодостаточен).
- ~10 фичуреров сбросили `@Lazy TwinLinkService`; тесты упростились (−314/+144).

## Риски и открытые вопросы

1. **Модель деплоя** (вопрос Тимура/Марине): blue-green/rolling? Если да — M4 поднимается до BLOCKER. При Flyway-at-startup — риска нет.
2. **Аудит прод-конфигураций** перед деплоем: pipeline-шаги филлера 2343 (многозначные link-поля → throw), конфиги с текстовыми полями-указателями (M3).
3. **0 прямых тестов** на новый публичный API `parseFieldValue`/`materializeFieldValues` — обязательное условие мержа.
4. **TwinService god-class** (143 public-метода, +170 строк): блок parse/materialize самоценен — кандидат на выделение (заодно почва для FieldTyperLink-split из ветки eda698488).
5. **ADR-заметка в PR** (Игорь): инвариант «items = far twins», точка ре-материализации, список непокрытых типов (Select, Singles) — иначе следующий этап TWINS-920 будет восстанавливать контекст археологией.

## Ограничения сессии

- Сборка не запускалась: buildSrc (Groovy) не компилируется под Java 25 (major version 69), JDK 21 в окружении не найден — проверка компиляции на пользователе (IDE).
- Тесты не запускались (Testcontainers-цена); все выводы — статический анализ с верификацией трасс по коду.
- Известный baseline: ~10 Filler/Head-тестов падают на чистом дереве — не регрессии ветки.

## Источники

- [Fowler — Strangler Fig Application](https://martinfowler.com/bliki/StranglerFigApplication.html), [Shopify Engineering — Strangler Fig](https://shopify.engineering/refactoring-legacy-code-strangler-fig-pattern)
- [Harness — Zero Downtime DB Migrations](https://www.harness.io/blog/zero-downtime-database-migrations-safe-schema-changes), [PlanetScale — Backward Compatible DB Changes](https://planetscale.com/blog/backward-compatible-databases-changes), [DeployHQ — Flyway migrations](https://www.deployhq.com/blog/master-your-database-migrations-with-flyway-a-comprehensive-guide-for-all-projects)
- [Vlad Mihalcea — JPA first-level cache](https://vladmihalcea.com/jpa-hibernate-first-level-cache/), [Hibernate forum — entity getters in loops](https://discourse.hibernate.org/t/is-it-a-problem-to-access-a-hibernate-entity-getter-in-a-for-loop/123), [To The New — N+1 production best practices](https://tothenew.com/blog/hibernate-n1-query-problem-causes-solutions-and-production-best-practices/)
- [Aikido — public API backward compatibility](https://www.aikido.dev/code-quality/rules/how-to-avoid-breaking-public-api-contracts-maintaining-backward-compatibility), [Zuplo — API backwards compatibility](https://dev.to/zuplo/api-backwards-compatibility-best-practices-5e40), [InfoWorld — backward-compatible REST APIs](https://www.infoworld.com/article/2261134/how-to-make-your-rest-apis-backward-compatible.html)

---

## Протокол дискуссии (сжато)

- **Раунд 1 (параллельные субагенты):** Марина — «не мержить» (BLOCKER temporal, MAJOR N+1/NPE/skip→throw/миграция); Игорь — «мержить с условиями» (silent-drop MAJOR, 0 тестов, ADR); Тимур — миграция безупречна технически, но необязательма функционально; Дмитрий и Виктор упали по rate limit, перезапущены.
- **Раунд 2 (столкновение):** BLOCKER temporalId подтверждён модератором по коду (полный след + отсутствие тестового прикрытия). Виктор вернулся с опровержением N+1 (Δ=0, механизм: loadTwinLinks-bulk + short-circuit + request-кэш); Марина сняла свой MAJOR. Silent-drop подтверждён механически (getValueType → Single-классы не в REFERENCE_VALUE_TYPES; достижимость через FillerFieldFromParams:37).
- **Раунд 3 (арбитражи):** silent-drop опровергнут Дмитрием (фабрика throw — мёртвый код, верифицировано модератором); N+1 закрыт в пользу Виктора (git show main: loadTwinLinks уже bulk-грузит dstTwins). FieldLookuper NPE уточнён до BLOCKER (@Transient-механизм). Финальный консенсус: мерж блокирован 2 BLOCKER'ами; направление — одобрено всеми.
