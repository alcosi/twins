# Протокол экспертной панели — PR TWINS-882 (factory processor refactoring)

**Дата:** 2026-07-21
**Задача:** Code review незакоммиченных изменений в `FactoryProcessorImpl.java` и `FactoryService.java` (цель — merge в main). Суть изменения — перенос загрузки condition-set'ов из per-call query (`findByTwinFactoryConditionSetIdAndActiveTrue`) в централизованную bulk-загрузку (`FactoryService.loadFactoryElements`), устранение N+1 при проверке условий фабрики.
**Тип:** Код-ревью (Java / Spring Boot / JPA)

**Вердикт панели:** 🛑 **НЕ мержить в текущем виде.** Два критичных behavioral-бага (B1, B2) — оба регрессии, внесённые именно этим PR. После обязательных правок (B1+B2+очистка) и минимальных тестов — approve.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор-фасилитатор (основной контекст)
- **Марина «Скальпель»** — критик / Devil's Advocate (Pre-Mortem)
- **Игорь «Телескоп»** — системный аналитик (зависимости / NFR / failure modes)

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring Boot enterprise-архитектор — *N+1, fetch-стратегии, @Transient-ловушки*
- **Виктор «Секундомер»** — performance-инженер — *верификация устранения N+1, bulk-паттерны*

---

## Исследовательская база

1. [N+1 Problem in Hibernate and Spring Data JPA — Baeldung](https://www.baeldung.com/spring-hibernate-n1-problem)
2. [Ignoring Fields With the JPA @Transient Annotation — Baeldung](https://www.baeldung.com/jpa-transient-ignore-field)
3. [N+1 query problem with JPA and Hibernate — Vlad Mihalcea](https://vladmihalcea.com/n-plus-1-query-problem/)
4. [Don't use transient fields — J.M. Lindbakk](https://lindbakk.com/blog/dont-use-transient-fields)
5. [JPA @Transient fields being cleared/null — Hibernate Forum](https://discourse.hibernate.org/t/jpa-transient-fields-being-cleared-null-on-callbacks-listener/11938/2)
6. [Performing a Project Premortem — Gary Klein, HBR](https://hbr.org/2007/09/performing-a-project-premortem)
7. [Preventing N+1 selects in JPA — Stack Overflow](https://stackoverflow.com/questions/13400285/preventing-n1-selects-in-jpa)

**Ключевые факты из исследования:** `@Transient`-поле не имеет контракта загрузки — JPA-провайдер его никогда не заполняет; любое забытое `loadConditionSet(...)` превращается в silent-null. Centralized bulk-loader работает только при 100% покрытии всех `@Transient` condition-set-полей. Идемпотентный loader + shared entity instance + result-cache — textbook-паттерн устранения N+1.

---

## Раунд 1 — Разведка (независимые позиции)

### Марина «Скальпель» (Pre-Mortem)
**Позиция:** Блокировать merge. Два critical-сценария отказа, оба подтверждены кодом.
**Pre-Mortem-сценарии:** (A) pipeline-step conditions silently bypassed → data-integrity/leak; (B) inactive conditions теперь вычисляются + lying-log «Skipping inactive»; (C) неверный результат кэшируется и размножается на все FactoryItem; (D) асимметрия «5 уровней загружены, 6-й забыт»; (E) wildcard import прячет будущие коллизии.
**Антипаттерны:** 5 закомментированных строк (одна с неверным именем метода), wildcard import, дрейф имён `getConditionSet`/`getTwinFactoryConditionSet`, мёртвый `throws`, асимметрия `loadConditionSet(s)`.
**Корректировка факта:** у `TwinFactoryTriggerEntity.twinFactoryConditionSet` тоже `@Transient` (EAGER висит на `twinTrigger`). Триггеры работают за счёт central-load, не JPA.
**Ключевой вопрос автору:** pipeline-step — intentional bypass или forgot-to-uncomment?

### Игорь «Телескоп» (системный анализ)
**Позиция:** Не merge. Разрыв контракта centralized-loader + регрессия active-фильтра.
**Failure modes:** silent-bypass шагов (Blocker, без защиты — ни NPE, ни warn); inactive-condition вычисляется (High, +NPE-риск при `null conditionerFeaturerId`); `conditionSet==null → true` — fail-open (Medium, data-loss для erasers).
**Tech debt:** гибрид @Transient + central-load + lazy-in-loop = shotgun surgery; 5 мёртвых строк; wildcard; дрейф имён; `checkCondition` public без контракта.
**Ключевой вопрос:** ввести ли тип-обёртку `LoadedConditionSet`, чтобы silent-bypass стал compile-error.

### Дмитрий «Бин» (Java/Spring)
**Позиция:** Блокировать. N+1 устранён идеологически верно, но A1 (pipeline-step) + A2 (active-фильтр) — merge-блокеры.
**Анализ fetch:** корректный bulk-pattern (один IN-query на тип отношения), идемпотентный `loadKit`. Скрытый N+1 остался: per-single `loadConditions` в `checkCondition` для незагруженных step condition-set'ов + `featurerService.getFeaturer` в цикле (давно, не регрессия).
**Важная находка:** central-load для триггеров НЕ избыточен (там тоже `@Transient`) — PR случайно закрыл вторую lacuna; значит pipeline-step — точно oversight, а не design.
**Антипаттерны:** A1 pipeline-step bypass; A2 нет `continue`; A3 5 закомментированных строк; A4 wildcard; A5 мёртвый repo-метод `findByTwinFactoryConditionSetIdAndActiveTrue`; A6 дрейф имён; A8 `log.info` на cache-hit (шум).
**Рекомендация:** R1 добить central-load для steps; R2 вернуть `continue` + серверный active-фильтр; R4 тесты.

### Виктор «Секундомер» (performance)
**Позиция:** MERGE GREEN при условии R2+R3 в этом же PR. N+1 устранён по-настоящему.
**Анализ N+1:** ДО — `K × N` запросов (K уникальных condition-set'ов × N FactoryItem); пример N=100×K=10×M≈20 ≈ **2000 запросов**. ПОСЛЕ — **K запросов** (по 1 на уникальный condition-set, kit шарится через shared entity + идемпотентный `loadKit` + result-cache для cachable). **Выигрыш ~100–200× по числу запросов.**
**Хвосты:** (A1) per-single `loadConditions` вместо одного полного bulk-IN; (A2) грузит inactive-строки без фильтра + нет `continue`.
**Рекомендация:** R1 один bulk-IN на все condition-set'ы factory в `loadFactoryElements`; R2 `continue`/active-фильтр; R3 `loadConditionSet(steps)`.
**Ключевой вопрос:** cachable-семантика при вложенных factory (`conditionSetResultCache` один на FactoryItem).

### Точки напряжения (выявлены Навигатором)
1. **B1 pipeline-step bypass — регрессия этого PR или pre-existing?** Разрешено: регрессия этого PR (старый код брал `getTwinFactoryConditionSetId()` — `@Column`, всегда заполнен — и делал реальный SQL; новый берёт `@Transient` null).
2. **Вердикт-формулировка:** Виктор «GREEN/approve», Марина+Игорь «блок». Но по существу все четверо сходятся: R2+R3 обязательны в этом же PR. Разногласие только в наклейке, не в содержании.
3. **Должен ли полный bulk-IN (R1) быть в этом PR или follow-up?** Виктор — в этом; Игорь/Дмитрий — optional.
4. **Тест как merge-gate или просто рекомендация?** Марина — gate; остальные — strongly recommended.

---

## Раунд 2 — Столкновение

### Повестка
B1 (pipeline-step), B2 (inactive), R1 (полный bulk), тест-гейтинг, fail-open-контракт.

### Дискуссия
- **Марина → Виктор:** твой вердикт «GREEN» вводит в заблуждение — у тебя те же два блокера (R2, R3). «GREEN» означает «после правок», а PR сейчас именно «до». Нужно единое слово: **блок как есть**.
- **Виктор:** принимаю. Переформулирую: «прирост реальный и стоит мержа, но контейнер (B1+B2) токсичен — мержить только вместе с фиксом». Согласен на «блок как есть».
- **Дмитрий → все:** ключевое доказательство, что B1 — oversight, а не design: автор ПРАВИЛЬНО добавил `loadConditionSets(triggers)`, закрыв `@Transient`-lacuna у триггеров. Забыт ровно один уровень (steps). Консистентность паттерна нарушена в одном месте.
- **Игорь:** плюсую. Гибрид @Transient + central-load + lazy-in-loop создаёт shotgun surgery — каждое новое `@Transient conditionSet`-поле будет требовать правки в трёх местах. Нужен либо guard-тест (reflection-скан), либо тип-обёртка.
- **Марина:** «lying log» — `"Skipping inactive"` пишется, но условие вычисляется. При инциденте ревьюер логов пойдёт по ложному следу. Это отдельный, недооценённый риск.
- **Виктор:** кэш-отравление (сценарий C Марины) уходит автоматически после B2 — неверный результат не будет вычислен и не закэшируется.

### Статус разногласий
- **Консенсус:** B1, B2 — обязательны до merge; очистка (C1–C5) — в этом же PR; N+1 действительно устранён.
- **Снято:** «регрессия или pre-existing» → регрессия этого PR (по диффу).
- **Снято:** формулировка вердикта → единый «блок как есть, approve после B1+B2+очистка».
- **Осталось мягкое расхождение:** R1 (полный bulk) в этом PR vs follow-up — решено как «рекомендовано в этом, допустимо в follow-up».
- **Остался открытым:** fail-open `conditionSet==null → true` для erasers/branches — контракт или баг? Требует ответа владельца домена.

---

## Раунд 3 — Углубление

### Фокус
(1) fail-open-контракт; (2) blast-radius B1 (использовались ли step-условия в проде); (3) cachable + вложенные factory.

### Дискуссия
- **Игорь:** `checkCondition(null) → return true` без лога — fail-open. Для eraser'а, который защищает «не стирать archived-твин», null-condition-set = data loss. Минимум — `log.warn`; желательно — явный контракт в JavaDoc или fail-closed для деструктивных операций.
- **Марина:** подтверждение oversight-характера B2 — в `runPipelineSteps` (стр. 237–240) тот же автор в том же PR пишет `if (!active) { log; continue; }` правильно. Идиома знакома — значит в `checkCondition` это пропущено, не задумано.
- **Виктор:** по blast-radius — если step-условия реально использовались в проде, B1 уже сейчас молча ломает бизнес-логику. Это первый вопрос автору ДО merge; ответ определяет срочность.
- **Дмитрий:** cachable при вложенных factory — `conditionSetResultCache` живёт на `FactoryItem`. Если один FactoryItem проходит через несколько вложенных factory (через `nextTwinFactoryId`), кеш не инвалидируется. После B1+B2 (все kit'ы загружены central до eval) расхождений быть не должно, но стоит явно проверить.

### Статус
- fail-open: помечен как открытый вопрос O1 (требует владельца домена); минимум — warn-log.
- blast-radius B1: открытый вопрос O2 автору.
- cachable+вложенность: после B1+B2 риск минимален, помечен как O3 (проверить).

---

## Найденные проблемы в коде

| ID | Файл:строка | Серьёзность | Описание |
|---|---|---|---|
| **B1** | `FactoryProcessorImpl.java:241` + `FactoryService.java:411` | 🔴 Blocker | Pipeline-step conditions silently bypassed. `getTwinFactoryConditionSet()` — `@Transient` (`TwinFactoryPipelineStepEntity.java:84`), централизованно НЕ грузится → `null` → `checkCondition` возвращает `true` → все условия шагов всегда выполняются. Регрессия этого PR (раньше `getTwinFactoryConditionSetId()` + SQL). |
| **B2** | `FactoryProcessorImpl.java:391–394` + `FactoryConditionService.java:152` | 🔴 Blocker | Inactive-условия теперь вычисляются. Нет `continue` после лога «Skipping inactive» + `findByTwinFactoryConditionSetIdIn` без active-фильтра (был `...AndActiveTrue`). Лог лжёт; inactive-условие может дать `result=false; break;` и инвертировать outcome. + NPE-риск при `null conditionerFeaturerId` у inactive-записи. |
| C1 | `FactoryProcessorImpl.java:113,148,190,226,276` | 🟡 Cleanup | 5 закомментированных строк-обрывков старой per-run загрузки. `:190` даже с неверным именем (`factoryBranchService.load`). `:226` — критично: это и есть забытый путь для B1. |
| C2 | `FactoryProcessorImpl.java:24` | 🟡 Cleanup | Wildcard import `org.twins.core.service.factory.*;` — был 4 явных. |
| C3 | `TwinFactoryConditionRepository.java:13` | 🟡 Cleanup | Мёртвый метод `findByTwinFactoryConditionSetIdAndActiveTrue` — 0 использований. |
| C4 | `FactoryProcessorImpl.java:408` | 🟢 Minor | `cacheConditionSetResultIfNeeded` объявляет `throws ServiceException`, но больше не вызывает ничего бросающего (убран `findEntitySafe`). |
| C5 | несколько entity | 🟢 Minor | Дрейф имён: `getConditionSet()` (pipeline/branch/eraser/filter) vs `getTwinFactoryConditionSet()` (step/trigger); `loadConditionSet` vs `loadConditionSets`. |
| R1 | `FactoryService.loadFactoryElements` | 🔵 Recommended | Полный bulk-IN: грузить conditions сразу для всех condition-set'ов factory одним запросом (сейчас — per-single в `checkCondition`). Устраняет оставшиеся K запросов. |
| O1 | `FactoryProcessorImpl.java:370,377` | ❓ Открытый | `conditionSet==null → return true` — fail-open без лога. Для erasers/branches — потенциал data loss. Контракт или баг? |
| O2 | — | ❓ Открытый | Использовались ли pipeline-step condition-set'ы в проде? Определяет blast-radius B1. |
| O3 | `FactoryItem` cache | ❓ Открытый | `conditionSetResultCache` при вложенных factory (`nextTwinFactoryId`) — переиспользуется ли FactoryItem? |

---

## Quality Gates ✓

- [x] Все 4 эксперта высказались (ни один не «пропал»)
- [x] Марина нашла контраргументы: strictest-вердикт (блок), подняла lying-log, кэш-отравление, асимметрию
- [x] Антипаттерны проверены каждым экспертом через свой чеклист (N+1, @Transient-ловушка, закомментированный код, wildcard, дрейф имён)
- [x] Рекомендации конкретные (код-сниппеты, имена методов, номера строк)
- [x] Риски имеют mitigation (для каждого блокера — конкретный фикс)
- [x] Источники с URL: 7
- [x] Разногласия документированы (вердикт-формулировка разрешена, R1-тайминг и тест-гейтинг зафиксированы как мягкие)

---

## Синтез

### Ключевые выводы
1. **N+1 устранён по-настоящему** (~100–200× по числу запросов). Архитектура верная: central bulk-load + идемпотентный `loadKit` + shared entity instance + result-cache. Автор правильно закрыл `@Transient`-lacuna у триггеров.
2. **B1 — pipeline-step conditions silently bypassed** — критичная регрессия этого PR. Один уровень (steps) забыт в `loadFactoryElements`, а `getTwinFactoryConditionSet()` там `@Transient`. Все условия шагов сейчас мёртвый код.
3. **B2 — inactive-условия теперь вычисляются** — регрессия из-за потерянного `continue` + утери серверного active-фильтра. Лог лжёт, кэш может отравиться.

### Рекомендации (по приоритету)

| # | Рекомендация | Приоритет | Обоснование | Кто поддерживает |
|---|---|---|---|---|
| 1 | **B1:** в `FactoryService.loadFactoryElements` после `loadFactoryPipelineSteps(pipelines)` собрать steps и вызвать `factoryPipelineStepService.loadConditionSet(pipelineSteps)` | Критический | Восстанавливает семантику step-условий; без этого — data-integrity-риск | Все 4 |
| 2 | **B2:** добавить `continue;` в цикл `checkCondition` после блока inactive; желательно вернуть серверный фильтр `findByTwinFactoryConditionSetIdInAndActiveTrue` | Критический | Восстанавливает семантику active-only; устраняет lying-log, кэш-отравление, NPE-риск | Все 4 |
| 3 | **C1:** удалить 5 закомментированных строк | Высокий | merge-гигиена; `:226` обязательно разрешить (вызов добавлен или удалён с комментарием) | Марина, Дмитрий |
| 4 | **T1:** integration-тесты: (a) step с condition-set, который должен отсечь item; (b) inactive-условие skipped; (c) reflection-скан «все @Transient conditionSet заполнены после loadFactoryElements» | Высокий (gate) | Регрессии не покрыты тестами — без T1 вернутся | Марина (gate), Игорь, Дмитрий |
| 5 | **R1:** полный bulk-IN всех conditions в `loadFactoryElements` (один запрос на factory) | Средний | Добивает N+1 до конца; дёшево, низкий риск регресса (loadKit идемпотентен) | Виктор (рекомендует в этом PR) |
| 6 | **C2/C3/C4:** явные импорты; удалить мёртвый repo-метод; убрать мёртвый `throws` | Средний | merge-гигиена | Все |
| 7 | **C5:** унифицировать имена condition-set-геттеров и `loadConditionSet(s)` | Низкий (отдельный PR) | снижает shotgun-surgery-риск | Игорь, Дмитрий |
| 8 | **O1:** задокументировать/залогировать fail-open при `conditionSet==null` (минимум `log.warn`) | Средний | data-loss-защита для erasers/branches | Игорь |

### Риски и открытые вопросы

| Риск/вопрос | Вероятность | Влияние | Mitigation / действие | Владелец |
|---|---|---|---|---|
| B1 ломает прод-конфиги со step-условиями | Зависит от O2 | Critical (data integrity / leak) | Фикс #1 + ответ на O2 до merge | Автор PR / domain-owner |
| B2 инвертирует condition-set'ы с inactive-условиями | 100% для таких сетов | High (бизнес-логика) | Фикс #2 | Автор PR |
| Fail-open `conditionSet==null` для eraser | Medium | High (data loss) | O1: warn-log / контракт | Domain-owner |
| cachable + вложенные factory (O3) | Low (после B1+B2) | Medium | Проверить переиспользование FactoryItem | Автор PR |
| Новый `@Transient conditionSet` снова забудут | Medium | High | T1(c) guard-тест / тип-обёртка `LoadedConditionSet` | Команда |

### Инсайты
- **Само доказательство oversight-характера B1:** автор корректно обработал триггеры (`loadConditionSets`) — а у триггеров тот же `@Transient`-паттерн. Значит шаг — именно забытое место, а не сознательное решение. Это снижает риск «вы что-то ломаете сознательно» и ускоряет фикс.
- **«Lying log» — недооценённый риск.** `log.info("Skipping inactive")` без `continue` — активный обман ревьюера логов при инциденте. Стоит отдельной строки в post-mortem.
- **Кэш-отравление как усилитель B2:** одна ошибка у первого FactoryItem размножается на весь батч через `conditionSetResultCache`. Само по себе (без B2) не проявляется.

### Нерешённые разногласия
- **R1 в этом PR vs follow-up:** Виктор настаивает на этом PR (дёшево, добивает N+1); Игорь/Дмитрий допускают follow-up. Решение панели: рекомендовано в этом, не блокер.
- **Тест как gate vs рекомендация:** Марина — жёсткий gate (без теста регрессия вернётся); остальные — strongly recommended. Решение: T1(a)+(b) — gate, T1(c) — рекомендация.

---

## Финальные позиции экспертов

- **Марина «Скальпель»:** Блок. Две независимые critical-регрессии (B1, B2), обе с потенциалом прод-инцидента. После минимального набора правок + интеграционного теста на step-условия — merge без новых раундов.
- **Игорь «Телескоп»:** Не merge. Silent-bypass шагов + регрессия active-фильтра + гибридный контракт загрузки = unacceptable risk для фабрики, управляющей lifecycle твинов. Минимум: B1+B2+очистка+guard-тест.
- **Дмитрий «Бин»:** Блок. Рефакторинг идеологически верный и N+1 реально устранён, но A1 (step bypass) + A2 (active) — merge-блокеры, оба фиксятся за 10 минут. После — approve.
- **Виктор «Секундомер»:** Прирост стоит мержа (~100×), но контейнер токсичен. Approve только с R2+R3 в этом же PR; R1 крайне рекомендован.

---

## Источники
1. https://www.baeldung.com/spring-hibernate-n1-problem
2. https://www.baeldung.com/jpa-transient-ignore-field
3. https://vladmihalcea.com/n-plus-1-query-problem/
4. https://lindbakk.com/blog/dont-use-transient-fields
5. https://discourse.hibernate.org/t/jpa-transient-fields-being-cleared-null-on-callbacks-listener/11938/2
6. https://hbr.org/2007/09/performing-a-project-premortem
7. https://stackoverflow.com/questions/13400285/preventing-n1-selects-in-jpa

---

*Протокол сгенерирован навыком «Экспертная панель». Файлы ревью: `core/.../featurer/factory/factoryprocessor/FactoryProcessorImpl.java`, `core/.../service/factory/FactoryService.java` (+ смежные `FactoryConditionService`, `FactoryPipelineStepService`, `TwinFactoryPipelineStepEntity`, `TwinFactoryTriggerEntity`, `TwinFactoryConditionRepository`).*
