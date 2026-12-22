# Протокол экспертной панели — code review TWINS-836 (SpecOnly: load method refactor)

**Дата:** 2026-12-18
**Задача:** Code review ветки TWINS-836 перед мержем в main. HEAD `e0d21f8ce`, 6 коммитов поверх merge-base `a30611a0a` (2026-12-11), diff `main...HEAD` ≈ 2789 строк: перевод EAGER `@ManyToOne` → SpecOnly §5-triple (raw FK id + `*SpecOnly` + `@Transient`) с `load*`-методами на родительских сервисах; часть 4 roadmap (DomainEntity и соседние: IdentityProvider, DomainType, Storage, I18nLocale); переписан `PermissionService.getCurrentPermissionSchema`.
**Тип:** Код-ревью
**Вердикт:** **MERGE WITH FIXES — в текущем виде НЕ мержить.** Один BLOCKER (останавливается scheduler удаления вложений), один MAJOR (N+1-регрессия на списковых эндпоинтах), один MAJOR (документы не синхронизированы). Объём фиксов ≈ 1 день.
**Обновление 2026-12-18:** все три must-fix применены (staged, без коммита) и проверены прогонами — блокеров и регрессий нет. Детали в блоке «Статус must-fix» ниже; should-fix не применялись.
**Обновление 2026-12-18 (после мержа `origin/main` в ветку, `5e3db3431`):** must-fix #2 переработан — в main уже был свой батч-хук `beforeReadChecks` (TWINS-969); собственная проводка `beforeValidateEntities` в `findEntities` удалена, overrides переведены на хук main; затем гвард `none` вынесен из overrides в родителя (`findEntities`, на место вызова хука), в `AttachmentService` (main) ставший мёртвым гвард убран. Всё закоммичено пользователем — `f58db9188`.
**Обновление 2026-12-18 (второй мерж `origin/main` — `7ab8783c7` TWINS-974 → merge `3cf838525`):** разрешение конфликтов проверено; исправлены 3 дефекта разрешения — оставленное поле `SpaceEntity.businessAccountAliasCounter` (колонку удаляет миграция main `974.01`), задвоенный `@Lazy` в `SpaceService`, `new SpaceService(spaceRepository)` в `SpaceServiceTest` (первые две закоммичены пользователем — `b8f914f6a`; правка теста — staged, без неё `compileTestJava` падает). Статус прогонов — в блоке «Статус must-fix».

> Формат: Раунд 1 — 5 независимых субагентов (веб-исследование + анализ по своим antipatterns, без видимости позиций друг друга). Раунды 2–3 — в основном контексте под модерацией Навигатора. Блокирующие утверждения подтверждены исполнением (repro-тест) либо чтением кода и SELECT-запросами к локальной БД; неподтверждённое помечено «⚠️ экспертное мнение».

---

## Вердикт и must-fix (коротко)

| # | Severity | Что | Где | Фикс | Объём |
|---|---|---|---|---|---|
| 1 | **BLOCKER** | Безопасный `load` в scheduler-потоке без ApiUser → `ScopeNotActiveException` → откат claim → файлы из хранилищ не удаляются, задачи навсегда `NEED_START` | `SchedulerAttachmentDeleteTaskRunner.java:68-75` → `AttachmentDeleteTaskService.java:57-62` | `loadStorageUnsafe` → `storageService.loadUnsafe(...)`; per-task safe load оставить; тест, падающий на текущем коде | ~15 строк + тест |
| 2 | **MAJOR** | N+1: per-entity `loadPermissionGroup` / `loadTwinClass` внутри `validateEntity(afterRead)` / `isEntityReadDenied` на списковых путях | `PermissionService.java:120-125`; `SpaceRoleService.java:96-101` | Батч-хук в `EntitySecureFindServiceImpl.findEntities` + overrides в `PermissionService` / `SpaceRoleService`. Реализовано на хуке main `beforeReadChecks` (TWINS-969, появился в main после HEAD ревью) — см. «Статус must-fix» | ~20 строк + тесты |
| 3 | **MAJOR** | Документы описывают уже несуществующее состояние | `ai/archive/plans/TWINS-836-plan.md`, `docs/conventions/load_method_pattern.md`, javadoc `SchedulerTaskRunner.afterCollect` | Синхронизировать тем же PR | ~30 мин |

Дополнительно (should-fix, не блокируют): явная доменная проверка storage в `AttachmentDeleteTask.run()`, тест на `getCurrentPermissionSchema`, тест на «тёмную иконку», пометка изменений поведения в описании PR, замер числа SQL до/после по #2.

---

## Статус must-fix (2026-12-18, применены в тот же день — staged, без коммита)

| # | Статус | Что сделано | Тесты |
|---|---|---|---|
| 1 BLOCKER | ✅ | `SchedulerAttachmentDeleteTaskRunner.afterCollect` → `attachmentDeleteTaskService.loadStorageUnsafe(...)` (→ `storageService.loadUnsafe`); per-task safe load в `AttachmentDeleteTask.run()` сохранён как fallback; `catch (ServiceException)` не расширяли (решение панели). Javadoc: `AttachmentDeleteTaskService.loadStorageUnsafe` + блок «No principal here» в `SchedulerTaskRunner.afterCollect` (правило: в хуке только `loadUnsafe` / `findEntitiesUnsafe`; прецеденты `HistoryService.loadTwinUnsafe`, `HistoryNotificationTaskService.loadHistory`, `AttachmentDeleteTaskService.loadStorageUnsafe`) | Новый `SchedulerAttachmentDeleteTaskRunnerScopeTest` (3): реальный `AnnotationConfigApplicationContext` с request-scope `ApiUser` / `AuthService` / `StorageService`, без Spring Boot и Docker. **Проверено на старом коде:** при временном откате на safe `loadStorage` тест падает с `ScopeNotActiveException` (лог `Temp/twins836_mustfix_regression_check.log`). `SchedulerAttachmentDeleteTaskRunnerTest` (+3: batch unsafe load, fallback при ошибке batch-загрузки, no-op без задач) |
| 2 MAJOR | ✅ (переработан после мержа main) | **Актуальное состояние (после мержа `origin/main`, `5e3db3431`):** в main уже был свой батч-хук `EntitySecureFindServiceImpl.beforeReadChecks(Kit<T, UUID>, ReadPermissionCheckMode)` (TWINS-969, `830247535`; вызывается в `findEntities` — сразу после `findByIdIn`, до per-entity-цикла; для кэшированных сервисов — только на cache miss; прецедент `AttachmentService`). Разрешение конфликта мержа оставило в `findEntities` **оба** хука → собственная проводка `beforeValidateEntities` удалена: `EntitySecureFindService`, `SchedulerService`, `SchedulerLogService` возвращены к версиям main (`beforeValidateEntities` снова только save-хук, сквозные override-ы без `throws`); в `EntitySecureFindServiceImpl` относительно main осталось единственное изменение — гвард перед вызовом хука. Overrides `PermissionService` (`loadPermissionGroup(batch)`) и `SpaceRoleService` (`loadTwinClass(batch)`) переведены на `beforeReadChecks`: прямой делегат базовому `load(...)`. Гвард `none == permissionCheckMode` **вынесен в родителя** — в `findEntities`, на место вызова хука (по указанию пользователя): для `none` хук не вызывается вообще, а `findEntitiesUnsafe` (путь `loadUnsafe` для scheduler-потоков) передаёт именно `none`; без гварда там выполнялся бы безопасный load → `ScopeNotActiveException` (тот же класс дефекта, что MUST-1). Ставший мёртвым гвард убран и из `AttachmentService` (прецедент main) | `EntitySecureFindServiceImplBeforeReadChecksTest` (12; контракт хука: один вызов на батч до per-entity проверок; вызывается и для пустого батча, и до удаления denied; **НЕ** вызывается при `none`-режиме, в том числе на пути `loadUnsafe`; нет вызова при `ifMissedThrows` с пропуском и на одиночном чтении; `findEntitiesSafe` передаёт `ifDeniedThrows`; GLOBAL-кэш — только cache miss), `BeforeReadChecksBatchLoadTest` (6: ровно один bulk `load` с незагруженными строками на батч для `findPermissionsForUser` и `SpaceRoleService.findEntitiesSafe`; батч разрешён до per-entity валидации; одиночное чтение — lazy-fallback; `loadUnsafe` — без безопасной загрузки). Старые `EntitySecureFindServiceImplBeforeValidateHookTest` / `BeforeValidateBatchLoadTest` удалены |
| 3 MAJOR | ✅ | `docs/conventions/load_method_pattern.md` (реальный алгоритм базового `load`, сигнатура с 4 аргументами, вариант A-unsafe `loadUnsafe`, вариант C для не-UUID PK, секции «Read-Path Batch Hook: `beforeReadChecks`» и «Scheduler Threads: Only Unsafe Loads», таблица примеров), `docs/architecture/service_secure_find_architecture.md` (хук, механика `ScopeNotActiveException`), `ai/archive/plans/TWINS-836-plan.md` (переаудит 2026-12-18: done 80 / ready 7 / partial 18 / audit 3 / blocked 4, legacy=52; записи об исправлении batch A и о batch B part 4) | — |

**Прогоны (JDK 21, `:twins-core:test`):**
- Целевой, 6 классов зоны (до упрощения хуков, см. ниже): **53 теста, 0 падений** (`EntitySecureFindServiceImplBeforeValidateHookTest` 8, `EntitySecureFindServiceImplLoadKitTest` 12, `BeforeValidateBatchLoadTest` 9, `SchedulerAttachmentDeleteTaskRunnerScopeTest` 3, `SchedulerAttachmentDeleteTaskRunnerTest` 17, `PermissionServiceSystemUserTest` 4) — `Temp/twins836_mustfix_tests.log`.
- **Упрощение хуков 2026-12-18 (по замечанию пользователя, после прогонов):** в overrides `PermissionService` / `SpaceRoleService` убраны `needLoad`-фильтры null-элементов и проверки `isEmpty` — оба стали прямыми делегатами базового `load(...)` (он сам выходит рано по null/empty; батч приходит из `findByIdIn` без null-элементов). Из `BeforeValidateBatchLoadTest` удалены 4 теста на null/empty (осталось 5). Этот шаг прогоном не подтверждался (нехватка памяти) — **перекрыт переработкой после мержа main и прогоном ниже**.
- Полный с must-fix: **3067 тестов, 51 failed, 44 skipped** — `Temp/twins836_mustfix_fulltest.log`.
- Полный на чистом HEAD `e0d21f8ce` (must-fix файлы во временном stash, восстановлены и сверены с бэкап-патчем): **3047 теста, 51 failed, 44 skipped**. Сравнение по именам тестов: **0 регрессий, 0 «починившихся»**, множества падений совпадают 1:1 (51 = 51), 21 новый тест зелёный, ни один общий тест не поменял статус. Прогон на HEAD остановлен системой по нехватке памяти на этапе генерации HTML-отчёта — после записи всех XML-результатов, итог валиден.
- **После мержа `origin/main` (`5e3db3431`) и переработки #2 (2026-12-18):** `compileJava` + `compileTestJava` чистые на merged-дереве; целевой набор 6 классов — **54 теста, 0 падений** (`EntitySecureFindServiceImplBeforeReadChecksTest` 12, `BeforeReadChecksBatchLoadTest` 6, `EntitySecureFindServiceImplLoadKitTest` 12, `SchedulerAttachmentDeleteTaskRunnerScopeTest` 3, `SchedulerAttachmentDeleteTaskRunnerTest` 17, `PermissionServiceSystemUserTest` 4) — `Temp/twins836_postmerge_tests2.log`, `Temp/twins836_postmerge_tests3.log`. Зона мержа (14 тест-классов из 8 коммитов main + тесты Permission/SpaceRole/Attachment/TwinClassService): 129 тестов, 1 падение — `StoragerStreamOwnershipTest.wrapFileStream_closesOnFailureWithoutMaskingIt`, новый тест main (TWINS-969), оба файла с main побайтово идентичны: тест ожидает, что исключение `close()` станет suppressed, а `Storager.wrapFileStream` закрывает поток в `finally` без try-with-resources → `IOException` маскирует исходное исключение. Падает на самом main, к ветке отношения не имеет. `StoragerLocalStaticTest` (был в baseline 51) теперь зелёный — починен на main. **Полный прогон после мержа не делался:** мерж меняет набор тестов, baseline «51» нужно переснять на merged-дереве.
- **После выноса гварда `none` в базовый класс (2026-12-18, закоммичено пользователем — `f58db9188`):** `compileJava` + `compileTestJava` чистые; целевой набор 8 классов — **65 тестов, 0 падений** (`EntitySecureFindServiceImplBeforeReadChecksTest` 12 — два теста на `none`-режим / `loadUnsafe` теперь утверждают, что хук НЕ вызывается; `BeforeReadChecksBatchLoadTest` 6; `EntitySecureFindServiceImplLoadKitTest` 12; `SchedulerAttachmentDeleteTaskRunnerScopeTest` 3; `SchedulerAttachmentDeleteTaskRunnerTest` 17; `PermissionServiceSystemUserTest` 4; `AttachmentServiceFieldActionGateTest` 7; `AttachmentServiceCopyFileTest` 4) — `Temp/twins836_liftguard_tests.log`, `Temp/twins836_liftguard_tests2.log`. Полный прогон по-прежнему не делался.
- **После второго мержа `origin/main` (`7ab8783c7`, TWINS-974 → `3cf838525`) и правок разрешения конфликтов (2026-12-18):** `compileJava` + `compileTestJava` чистые; 18 классов (целевой набор хука + зона TWINS-974: `TwinAliasServiceTest`, `TwinServiceFailedAliasTwinsTest`, `SpaceServiceTest`, `TwinEntityBasicFieldTest`, `TwinFieldServiceTest`, `TwinService*Test`, `TwinClassService*Test`) — **148 тестов, 5 падений, 2 skipped**; все 5 — `TwinServiceResolveTwinReferencesTest$ParseFieldValue` (NPE `twinClassFieldService` в фикстуре, входил в baseline 51, падает с обеих сторон каждого мержа), целевой набор хука 65/65 — `Temp/twins836_merge974_tests.log`. Полный прогон не делался.
- Все 51 падение — baseline, к must-fix отношения не имеют: интеграционные (`*IntegrationTest` ×19) — не поднимается ApplicationContext (нет Docker); фикстуры featurer-тестов после мержа main (`ConditionerTwinAssignee…` ×3 — NPE `this.twinService`; `FillerFieldFrom…` ×3 и `RecomputerField…` ×3 — `WantedButNotInvoked`); `IdentityProviderAlcosiTest` ×7 (`URI is not absolute`, Spring Boot 4); `TrustorEncryptedTest` ×4, `StoragerLocalStaticTest`, `I18nServiceTranslateToLocaleTest`, `TwinClassFieldServiceDuplicateTest`, `TwinClassFieldValidatorServiceTest`, `FieldTyperBaseHeadFieldTest` ×2, `FieldTyperI18nTest`, `TwinServiceResolveTwinReferencesTest$ParseFieldValue` ×5 — известный шум.

**Не применено (should-fix, не блокируют мерж):** явная доменная проверка storage в `AttachmentDeleteTask.run()`; тест на `getCurrentPermissionSchema`; тест на «тёмную иконку» `updateDomainIcons`; javadoc `loadStorages` (изменение семантики на safe load); `DOMAIN_LOCALE_UNKNOWN` в `DomainLocaleService`; `super.beforeCollectionConversion` в 6 мапперах; пометка изменений поведения (`getCurrentPermissionSchema`, тёмная иконка, `loadStorages`) в описании PR / коммитах; замер числа SQL до/после по #2.

---

## Состав панели

### Ядро
- **Алексей «Навигатор»** — модератор
- **Марина «Скальпель»** — критик / Devil's Advocate
- **Игорь «Телескоп»** — системный аналитик

### Динамические специалисты
- **Дмитрий «Бин»** — Java/Spring — *подключён: EAGER→LAZY + `@Transient`, `load*`-методы, Spring-контекст*
- **Олег «Замок»** — Security — *подключён: deny-by-default, доменная изоляция при `loadUnsafe`, кэш base-класса*
- **Виктор «Секундомер»** — Performance — *подключён: N+1, батч-загрузка, fallback-путь scheduler'а*

## Исследовательская база

- `Temp/twins836_review_diff.txt` — полный diff `main...HEAD` (2789 строк), прочитан целиком всеми экспертами.
- `Temp/twins836_mergetree_origin_main.txt` — merge-tree против `origin/main`: **0 конфликтов** (`origin/main` на 4 коммита впереди merge-base: `2d8ae8632` TWINS-970, `2a9915f26`, `830247535` TWINS-969, `cb426d4d6` TWINS-935).
- Код: `EntitySecureFindServiceImpl` / `EntitySecureFindService`, `SchedulerTaskRunner` и все runner'ы, `AuthService` / `ApiUser`, `StorageService`, `PermissionService`, `PermissionGroupService`, `TwinClassService`, `SpaceRoleService`, `DomainService`, `IdentityProviderService`, `AttachmentDeleteTask*`, мапперы домена/BA/twin class.
- Локальная БД (только SELECT): `storage` — 4 строки, все системные (`domain_id IS NULL`); `twin_attachment_delete_task` — пусто; `twin` — 2319 строк, 0 с `permission_schema_id IS NULL`.
- Сборка/тесты (JDK 21): `:twins-core:compileJava` и `:twins-core:compileTestJava` — чисто. 88 unit-тестов в затронутой зоне: **81 pass / 7 fail**, все 7 — `IdentityProviderAlcosiTest` (`IllegalArgumentException: URI is not absolute`), файлы последним трогал «TWINS-867: spring boot 4 (#1047)» — не регрессия ветки. Интеграционные/startup-тесты локально невозможны (нет Docker).
- Repro: временный тест `TmpApiUserRequestScopeReproTest` (создан, исполнен, удалён; индекс чист) — см. «Факт A».
- Веб-источники — в конце протокола.

---

## Раунд 1 — Разведка (независимые позиции)

**Все пятеро: MERGE WITH FIXES; до фикса #1 — DO NOT MERGE.** Совпадение блокера у пяти независимых агентов — сильный сигнал, поэтому Навигатор проверил его исполнением (Раунд 2, Факт A).

### Марина «Скальпель» (критик)
**Вердикт:** MERGE WITH FIXES. «Механика миграции аккуратна и единообразна, но ветка ломает работающий шедулер очистки хранилищ».
- **#1 BLOCKER** — `SchedulerAttachmentDeleteTaskRunner.afterCollect` → безопасный load + `catch (ServiceException)`; задокументированный fallback в per-task недостижим для реального класса исключения. Тест вне request-context с реальным `AuthService`. (`SchedulerAttachmentDeleteTaskRunner.java:69-75`, `AttachmentDeleteTaskService.java:57-61`)
- **#2 MAJOR-low** — per-entity safe-load внутри хуков прав/валидации: `SpaceRoleService.java:97-101`, `PermissionService.java:120-126`.
- **#3 MINOR→must (дёшево)** — синхронизировать `load_method_pattern.md` (сигнатура, `LoadedField`, `loadUnsafe`, правило для scheduler-потоков) и roadmap (запись part 4: DomainEntity, `DomainViewRestDTOMapper`, `IdentityProviderService`, фикс тёмной иконки, `loadStorages`; счётчики 64/79/65 → одно число).
- **#4 MINOR** — тест на `getCurrentPermissionSchema` (обе ветки) + пометка изменения поведения.
- Should-fix: тест на `updateDomainIcons` (тёмная иконка), `DOMAIN_LOCALE_UNKNOWN` в `DomainLocaleService.java:83`, javadoc на `loadStorages`, `super.beforeCollectionConversion` в 6 мапперах, правило «refactor и behavior-change — разными коммитами»; коммит `17b6198ca` подписан «TWINS-965: work log APIs» внутри ветки TWINS-836.
- Вопросы: бывают ли `storage` с `domain_id` NULL или чужим доменом (тогда per-task safe load свалит задачу в FAILED)?; замер N+1 до/после; приемлем ли цикл `DomainService ↔ IdentityProviderService` через `@Lazy`; можно ли в юнит-окружении поднять реальный `@RequestScope`-прокси, чтобы тест #1 падал на текущем коде?

### Дмитрий «Бин» (Java/Spring)
**Вердикт:** MERGE WITH FIXES. Реализация по канонам платформы; один блокер + один MAJOR.
- **B1 BLOCKER** — `loadUnsafe` для batch-загрузки storage в `afterCollect` + `catch (Exception)` + тест без ApiUser. «Без этого scheduler удаления attachment'ов неработоспособен после мержа».
- **M1 MAJOR** — batch-предзагрузка `permissionGroup` в `PermissionService.findPermissionsForUser` (или base-hook в `findEntities`).
- Should-fix / NIT: javadoc на изменившие семантику `load*` (`loadStorages` и др.); фикс тёмной иконки и переписанный `getCurrentPermissionSchema` пришли под видом рефакторинга — нужны тесты и пометки в сообщении коммита.
- Проверено — не баг: `BusinessAccountInitiator.init` больше не выставляет runtime-поле `permissionSchema` — безопасно, tier выставляется вызывающим кодом (`DomainBusinessAccountService:132`), мапперы BA загружают схему сами. Одиночные чтения: было 1 SELECT с JOIN → стало 2 SELECT по PK (нейтрально).
- Вопрос к Навигатору: в roadmap заявлено «afterCollect fix STAGED (loadUnsafe)» — в HEAD его нет; где находится staged-фикс? (Ответ: утерян — Факт E.)

### Игорь «Телескоп» (системный аналитик)
**Вердикт:** MERGE WITH FIXES.
- **#1 BLOCKER** — `AttachmentDeleteTaskService.loadStorageUnsafe` + вызов в `afterCollect`; safe single-load в `AttachmentDeleteTask.run()` оставить.
- **#2 MAJOR** — обновить roadmap (part 4, счётчики ~98 → 101) и `load_method_pattern.md` (сигнатура, `loadUnsafe`, String-PK, `afterCollect`, примеры) — тем же PR.
- **#3 MAJOR** — батч-хук `beforeValidateEntities` в `EntitySecureFindServiceImpl.findEntities` + override в `PermissionService` — «или осознанно в follow-up, решение пользователя».
- **#4 MINOR (follow-up)** — attempt-счётчик/dead-letter для `attachment_delete_task`, `SKIP LOCKED` в collect.
- **#5 MINOR** — проверка данных по `permission_schema_id IS NULL` до слияния.
- Все 12 transient-читателей `DomainEntity` найдены и покрыты load'ом (`IdentityProviderService:97-98`, `DomainViewRestDTOMapper`, `DomainViewPublicRestDTOMapper:26-27, 50-51`, `DomainService`).

### Олег «Замок» (Security)
**Вердикт:** DO NOT MERGE в текущем виде → MERGE WITH FIXES после must-fix #1. «Design — pass (SpecOnly + безопасный `load()` усиливает deny by default). Build — fail. Runtime — fail».
- **BLOCKER-1** — `loadUnsafe` + **явная проверка домена в `AttachmentDeleteTask.run()`** + `catch (RuntimeException)` + тест с реальным `AttachmentDeleteTaskService` без request context. Упомянут альтернативный вариант A — убрать override `afterCollect` целиком.
- **MAJOR-2 (follow-up в базовом классе, до следующих батчей roadmap)** — cache-hit в `findEntitySafe`/`findEntitiesSafe` не повторяет доменную проверку, ключ кэша GLOBAL не содержит домен (`EntitySecureFindServiceImpl.java:148-159, 165-167, 257-266`; CWE-863/288) → домен в ключе или re-check на hit; `TwinClassService` → REQUEST; правка `service_secure_find_architecture.md:69-75`, где заявлено обратное.
- **MINOR-3** — `SpaceService.isEntityReadDenied → false`: домен через twin или `UnsupportedOperationException` до экспозиции. **MINOR-4** — javadoc хука + раздел про фоновые потоки в docs. **MINOR-5** — алерт на серию отказов runner'а + attempt counter. NIT: guard `defaultIdentityProviderId` в `DomainService.loadDomainType`; переименовать `getCurrentPermissionSchema` → `getTwinPermissionSchema`.
- Гигиена: учётные данные БД лежат в `CLAUDE.md` открытым текстом (в репозитории) — вынести в локальный незакоммиченный файл/секрет.

### Виктор «Секундомер» (Performance)
**Вердикт:** MERGE WITH FIXES.
- **P1 BLOCKER** — `loadStorageUnsafe` в `afterCollect` + `catch (Exception)` + тест на unsafe-вызов. `origin/main` уже содержит TWINS-970 (`2d8ae8632`) — после rebase сверить подход.
- **P2 MAJOR** — батч-предзагрузка «ног» в `findEntities` через `beforeValidateEntities` (база, zero-change) + overrides; желательно REQUEST-кэш `PermissionGroupService`. Числа: список twin class было 1+⌈G/64⌉ ≈ 2 SELECT → стало 1+L; permissions пользователя 1+P (локально P ≈ 344 при 8 группах — было 2 SELECT с EAGER JOIN); space roles 1+D при холодном кэше.
- **P3 MAJOR** — нет замеров до/после для затронутых эндпоинтов (списки twin class, user permissions `UserPermissionListController:59,83,109,133`, space roles); цифры — в описание PR. Prometheus-экспорт выключен, `pg_stat_statements` не установлен.
- Should-fix: javadoc хука + правило в docs. NIT: нет индекса по `twin_attachment_delete_task.status`, нет `FOR UPDATE SKIP LOCKED` (два инстанса могут забрать один батч).

---

## Карта согласий и разногласий после Раунда 1

**Согласие (5/5):** BLOCKER в `afterCollect`; вердикт; per-task safe load оставить; механика SpecOnly-миграции корректна.
**Большинство (4/5):** N+1 — must-fix (Марина оценила как MAJOR-low; Игорь допускает осознанный follow-up).
**Большинство (4/5):** docs — must-fix тем же PR.
**Расхождения → точки напряжения Раунда 2:**
- T1 — какой именно класс исключения и всегда ли он возникает (Марина/Игорь/Олег: «всегда»; Виктор: «если доменная проверка пройдёт — постоянный fallback»).
- T2 — BLOCKER безусловный или data-dependent? (следствие T1)
- T3 — per-task путь: оставить safe (Дмитрий, Игорь, Виктор) или тоже `loadUnsafe` (вопрос Марины)? Нужна ли явная проверка домена (Олег, Виктор, Игорь)?
- T4 — ловить ли в хуке `Exception`/`RuntimeException` (Дмитрий, Марина, Игорь, Виктор, Олег) — и что это значит для транзакции claim.
- T5 — где чинить N+1: в базе (Дмитрий/Игорь/Виктор) или локально в точках чтения (Марина)?
- T6 — P3 Виктора (нет замеров) — блокер или should-fix?
- T7 — MAJOR Олега по кэшу: в этот PR или follow-up?

---

## Раунд 2 — Столкновение

Навигатор выкладывает новые факты, полученные проверкой между раундами:

- **Факт A (исполнено).** `ApiUser` — `@Component @RequestScope` (`ApiUser.java:27-31`), в singleton `AuthService` внедрён CGLIB-прокси (`ApiUser$$SpringCGLIB$$0`, `AuthService.java:25, 29-34`). Вызов любого метода прокси вне web-запроса и без thread-local бросает `org.springframework.beans.factory.support.ScopeNotActiveException` («Scope 'request' is not active for the current thread») — это `RuntimeException` (`BeanCreationException → FatalBeanException`), `instanceof ServiceException == false`. Поскольку `ServiceException` — checked, `catch (ServiceException e)` в `afterCollect` его не ловит.
- **Факт B (код + БД).** Срабатывание **data-dependent**: `isDomainAccessDenied` возвращает `false` при `entityDomainId == null` (`EntitySecureFindServiceImpl.java:346-352`), а `StorageService.validateEntity` (`featurerService.getFeaturer`) ApiUser не трогает. Значит, падает **только если ожидающая задача ссылается на storage с `domain_id IS NOT NULL`**. Такие storage создаёт `StorageService.createStorages:97-98` (`apiUser.getDomainId()`), т.е. любое хранилище, созданное через storage API. В локальной БД все 4 storage системные, таблица задач пуста — локально не воспроизводится.
- **Факт C (git).** На `origin/main` уже вмержен TWINS-970 `2d8ae8632` (2026-12-14, #1136) — тот же класс дефекта для `TwinTriggerTask`: «secure load hits request-scoped apiUser and fails here»; фикс — `loadTwinUnsafe` → `twinService.loadUnsafe(...)` **до** `authService.setThreadLocalApiUser(...)`. В ветку TWINS-836 этот коммит не входит (merge-base `a30611a0a`, 2026-12-11).
- **Факт D.** Хук `beforeValidateEntities(Collection<T>, EntityValidateMode)` существует (`EntitySecureFindService.java:27-39`, default no-op `EntitySecureFindServiceImpl.java:375-378`), вызывается только из save-пути `validateEntities` (:444) и не из `findEntities` (:108-124); **overrides в `core/src/main` — ноль**. `PermissionService`/`PermissionGroupService` не переопределяют `getCacheSupportType` → NONE → `findEntitiesSafe` идёт напрямую в `findEntities`.
- **Факт E (git).** Заявленный в заметках «afterCollect fix STAGED 2026-12-16 (loadUnsafe)» отсутствует: ни в HEAD, ни в рабочем дереве, ни в stash, ни в каком-либо коммите любого ref (`git log --all -S"loadStorageUnsafe"` пуст; dangling-stash коммитов после 2026-12-10 нет). Вместе с ним из индекса исчезли и batch D parts 1–2, записанные как staged 15–16.12 (`TwinChangeTaskEntity`, `TwinMarkerEntity`, `TwinTagEntity` — 0 `@Transient`; `SchedulerTwinChangeTaskRunner` без `afterCollect`; тесты `TwinTagServiceLoadTest`/`TwinMarkerServiceLoadTest` отсутствуют). Либо работа перенесена в другую копию репозитория, либо утеряна при зачистке рабочего дерева 17.12; восстановление — IDEA Local History либо повторное применение правок из транскриптов сессий 15–17.12. Фикс блокера нужно написать заново в любом случае.
- **Поправка модератора:** `spring.main.allow-circular-references=true` присутствует во всех профилях и тестовых ресурсах (`application.properties:15`) — цикл `DomainService ↔ IdentityProviderService` через `@Lazy` не упадёт при старте; претензии Игоря к растущему клубку `@Lazy` — архитектурные, не runtime.

### T1/T2 — класс исключения и условие срабатывания
- **Навигатор:** Факты A и B закрывают вопрос о классе исключения, но меняют формулировку: «падает всегда» → «падает при presence доменных storage».
- **Марина (Devil's Advocate):** «Тогда BLOCKER завышен: на всех известных окружениях storage системные, удаление вложений работает. Понижайте до MAJOR с follow-up».
- **Олег:** «Возражаю. Storage API (TWINS-960/969, уже на main) штампует storage доменом — это штатный сценарий, а не экзотика. Домен, создавший своё хранилище и выбравший его для attachments, после мержа получает: batch-load падает → `afterCollect` бросает RuntimeException внутри `transactionTemplate.execute` → claim откатывается (`SchedulerTaskRunner.java:93-106`, контракт хука :127-137) → каждые N секунд тот же откат с full stack trace, задачи вечно `NEED_START`. Тихая остановка удаления файлов = рост внешнего хранилища, которого учёт не видит: триггер списывает счётчики домена и BA в момент удаления attachment-строки, до физического удаления файла (`V1.4.37.02:63-64`)». *(Проверено Навигатором по миграции: `decrease_business_acc_counters` / `decrease_domain_counters` выполняются до вставки строки в `twin_attachment_delete_task`.)*
- **Виктор:** «TWINS-970 на main — доказательство, что этот класс дефекта уже доход до боя на этой неделе. Плюс даже «благополучный» NULL-domain сценарий на ветке до фикса — это batch-load со 100% успехом, а любой `ServiceException` (например, битый `storage_id`) уводит в per-task fallback ценой N одиночных SELECT; это норм, но должно быть осознанным».
- **Игорь:** «Severity не меняется. Но в протоколе условие срабатывания обязано быть точным — иначе в env, где не сработало, дефект посчитают выдумкой. И нужна SQL-проверка перед выкаткой: `select count(*) from storage where domain_id is not null;`».
- **Марина (принимает):** «Снимаю возражение по severity при условии, что условие записано точно и проверка по env включена в план». → **Консенсус: BLOCKER, условие data-dependent, фикс обязателен до мержа.**

### T3 — per-task путь: safe или unsafe? Нужна ли явная проверка домена?
- **Марина:** «Вопрос Олегу стоял так: если бывают `storage` с чужим доменом, per-task safe load и после фикса #1 будет валить задачу в FAILED c `UUID_UNKNOWN`. Может, и его перевести на `loadUnsafe`?»
- **Олег:** «Нет. Per-task — единственное место, где доменная проверка ещё выполняется: там ApiUser выставлен из задачи (`AttachmentDeleteTask.java:45`) и `StorageService.isEntityReadDenied` сравнивает домена. Но после batch-предзагрузки `entity.getStorage() != null` → `loadStorage(entity)` — no-op (`AttachmentDeleteTaskService.java:51-55`), т.е. в штатном пути проверки нет вовсе. Отсюда моя явная проверка в `run()`: `storage.domainId == null || storage.domainId == task.domainId`, иначе FAILED».
- **Игорь:** «По построению расхождений нет: `domain_id` и `storage_id` задачи ставит триггер из системных данных (домен twin-класса + storage вложения), не клиент. Локально 0 расхождений (⚠️ по локальной БД; прод не видел)».
- **Виктор:** «А без `FOR UPDATE SKIP LOCKED` два инстанса могут забрать один батч — но это pre-existing и к домену отношения не имеет».
- → **Консенсус:** per-task safe load остаётся как есть (он и есть fallback на случай, когда batch не заполнил storage); явная проверка домена в `run()` — should-fix внутри #1 (3 строки, детерминированность вместо «защита только при упавшем batch»).

### T4 — policy catch в `afterCollect`
- **Дмитрий, Марина, Игорь, Виктор (Раунд 1):** расширить до `catch (Exception)`/`RuntimeException`, чтобы задокументированный fallback стал достижимым.
- **Олег (возражение):** «После ухода на `loadUnsafe` scoped-прокси из batch-пути исчезает. Остаются: (а) `ServiceException` — битый `storage_id`, неизвестный featurer — это per-entity бизнес-ошибка, fallback в per-task правилен: FAILED получат только больные задачи; (б) инфраструктурные `DataAccessException` — транзиентны, rollback claim и ретрай на следующем тике лучше, чем перевести все N задач в терминальный FAILED (ретrying нет — attempt counter только в follow-up). А blanket catch возвращает нас ко (б) как раз тогда, когда он хуже всего. Плюс blanket catch внутри транзакции claim ловит исключение, которое repository-прокси уже пометил rollback-only — получим `UnexpectedRollbackException` на commit и тот же откат, но с мусором в логе».
- **Виктор:** «Согласен по инфраструктурным. Мой аргумент за широкий catch был только про scoped-прокси — он закрыт `loadUnsafe`».
- **Дмитрий:** «Принимаю при условии, что контракт закреплён: javadoc хука + тест, который падает, если в batch-пути снова появится safe load. Иначе через месяц кто-то «улучшит» обратно».
- **Марина:** «Мне достаточно теста с реальным `@RequestScope`-прокси — он ловит класс, а не симптом».
- → **Консенсус (раунд 3):** `catch (ServiceException)` оставить как есть; javadoc хука фиксирует: «бизнес-ошибки → per-task fallback; всё остальное → откат claim и ретрай»; тест — контекстный (Факт A показывает, что он подъёмен без Spring Boot и без Docker).

### T5 — где чинить N+1
- **Марина:** «Против базы в этом PR: `EntitySecureFindServiceImpl.findEntities` — точка, через которую идут `load*` всех ~100 сервисов; hook будет предзагружать «ноги» и для строк, которые потом отфильтруются как denied, — лишние запросы; меняется порядок «read check → validate» на «preload → read check → validate» для всех».
- **Игорь:** «Zero-change доказан: overrides хука нет, default — no-op; для существующих потребителей поведение байт-в-байт прежнее. `findEntitiesSafe` для GLOBAL/REQUEST-кэшируемых сервисов зовёт `findEntities` только по промахам — их это тоже не меняет. Подпись хука получает `throws ServiceException` — оба вызывающих уже бросают».
- **Виктор:** «Локальный вариант закрывает только `findPermissionsForUser`; список twin class идёт через `TwinClassService.loadPermissions` (`TwinClassService.java:253-266`) → `LoadedField`-перегрузку базового `load` — там per-entity загрузка происходит внутри `validateEntity(afterRead)`, снаружи к ней не подобраться без дублирования логики. Хук — единственная точка, которая закрывает оба пути и `SpaceRoleService`».
- **Дмитрий:** «Поддерживаю хук как предпочтительный вариант; локальный вариант в `findPermissionsForUser` (`loadPermissionGroup(user.getPermissions())` перед `findEntitiesSafe`) — 2 строки, если пользователь хочет оставить PR чисто рефакторингом. Но тогда M1 останется на списке twin class и в `SpaceRoleService`».
- **Олег:** «Предзагрузка до read check не утечёт: сами `load*` — safe, со своими доменными проверками; denied строка всё равно бросит/отфильтруется».
- → **Консенсус:** рекомендация — базовый хук (вариант A); локальный минимальный (вариант B) — компромисс, оставляющий 2 из 3 регрессий. Выбор за пользователем (Игорь), панель — за A. Правило пользователя «чинить базу с zero-change proof» здесь выполнено.

### T6/T7 — замеры и кэш
- **Виктор:** «Без замеров мы не узнаем, сколько реально стоит регрессия и помог ли фикс». **Игорь/Марина:** «Как блокер — нет: это процессный пункт, цифры можно снять после фикса #2». → **Консенсус:** should-fix — минимальный замер числа SQL для 2–3 регрессировавших эндпоинтов до/после фикса #2, в описание PR.
- **Олег:** «Cache-hit без доменной проверки — CWE-863, хочу в этот PR». **Марина:** «Это pre-existing базового класса, не регрессия ветки; тащить в PR про load-методы — раздувание». **Игорь:** «Но roadmap масштабирует `load*` на 80+ сущностей, значит попаданий в кэш станет больше — до следующих батчей». → **Консенсус:** follow-up с тикетом, **до** следующего батча roadmap.

---

## Раунд 3 — Углубление (конкретные решения)

### Fix #1 — scheduler (BLOCKER)

```java
// AttachmentDeleteTaskService — рядом с loadStorage(Collection)
public void loadStorageUnsafe(Collection<AttachmentDeleteTaskEntity> srcCollection) throws ServiceException {
    storageService.loadUnsafe(srcCollection,
            AttachmentDeleteTaskEntity::getStorageId,
            AttachmentDeleteTaskEntity::getStorage,
            AttachmentDeleteTaskEntity::setStorage);
}

// SchedulerAttachmentDeleteTaskRunner:68-75
@Override
protected void afterCollect(Collection<AttachmentDeleteTaskEntity> collectedEntities) {
    try {
        attachmentDeleteTaskService.loadStorageUnsafe(collectedEntities);   // no ApiUser on scheduler thread
    } catch (ServiceException e) {                                          // business failures only → per-task fallback
        log.error("Batch storage load failed for {} attachment delete task(s), falling back to per-task load: {}", collectedEntities.size(), e.log());
    }
}
```

Should-fix внутри #1 — явная доменная проверка в `AttachmentDeleteTask.run()` после получения storage:
```java
if (storage.getDomainId() != null && !storage.getDomainId().equals(attachmentDeleteTaskEntity.getDomainId()))
    throw new ServiceException(ErrorCodeCommon.UUID_UNKNOWN, "storage belongs to another domain"); // → FAILED
```

Именование — по прецеденту TWINS-970 (`loadTwinUnsafe` / `loadTwinsUnsafe`): `loadStorageUnsafe`. Javadoc хука `SchedulerTaskRunner.afterCollect` (:127-137) дополнить: «выполняется в scheduler-потоке без ApiUser → разрешён только `loadUnsafe`; `ServiceException` → per-task fallback, любое другое исключение → откат claim и ретрай».

**Тест (регрессионный, падает на текущом коде):** в `SchedulerAttachmentDeleteTaskRunnerTest` (уже есть 3 AfterCollect-теста с моками — проблему не видят) добавить контекстный тест по образцу repro: `AnnotationConfigApplicationContext` + `registerScope("request", new RequestScope())` + реальные `AuthService`, `ApiUser`, мок `ApiUserResolverService`; реальный `AttachmentDeleteTaskService` с моком `StorageService` не годится для доказательства — нужен реальный `StorageService` с моком `FeaturerService` и storage с **non-null** `domainId` (иначе `isDomainAccessDenied` уходит по null-ветке и тест зелёный на сломанном коде — Факт B). Вызов `afterCollect` на обычном потоке: сейчас — `ScopeNotActiveException`, после фикса — storage заполнен. Минимум, если контекстный тест не подъёмен: `verify(storageService).loadUnsafe(...)` + `verify(storageService, never()).load(...)` — ловит симптом, а не класс.

### Fix #2 — N+1 (MAJOR), вариант A (рекомендуется)

> **Примечание (после мержа `origin/main` в ветку, 2026-12-18).** В main уже существовал хук с тем же назначением — `EntitySecureFindServiceImpl.beforeReadChecks(Kit<T, UUID>, ReadPermissionCheckMode)` (TWINS-969, `830247535`; вызывается в `findEntities` безусловно, прецедент `AttachmentService`). Фикс реализован на нём, а не на `beforeValidateEntities`: актуальный код — в блоке «Статус must-fix». Ниже — исходная рекомендация панели (на HEAD ревью `e0d21f8ce` хука `beforeReadChecks` ещё не было).

```java
// EntitySecureFindServiceImpl.findEntities: после findByIdIn (:113), перед циклом
Kit<T, UUID> kit = entitySmartService.findByIdIn(entityIds, entityRepository(), entityGetIdFunction(), findMode);
beforeValidateEntities(kit.getCollection(), entityValidateMode);     // batch pre-load hook (default no-op)

// EntitySecureFindService: у хука появляется throws ServiceException (вызывающие уже бросают)

// PermissionService
@Override
public void beforeValidateEntities(Collection<PermissionEntity> entities, EntitySmartService.EntityValidateMode mode) throws ServiceException {
    if (EntitySmartService.EntityValidateMode.afterRead.equals(mode))
        loadPermissionGroup(entities);          // 1 bulk SELECT вместо P одиночных; базовый load() сам выходит по null/empty
}

// SpaceRoleService
@Override
public void beforeValidateEntities(Collection<SpaceRoleEntity> entities, EntitySmartService.EntityValidateMode mode) throws ServiceException {
    loadTwinClass(entities);                    // isEntityReadDenied станет no-op per entity
}
```
Условия: overrides обязаны пропускать null (kit может содержать null для пропущенных id); override `PermissionService` ограничен `afterRead`, чтобы save-путь (`validateEntities` → тот же хук) не изменился. Кэш `PermissionGroupService` → REQUEST — опционально (вопрос Олегу о безопасности кэша в рамках домена остаётся открытым — ⚠️ не проверялось).

Тест: unit — `findPermissionsForUser` для N permissions вызывает `permissionGroupService.load(Collection…)` ровно 1 раз; для twin-class списка — число вызовов `findEntitiesSafe` групп не растёт с L.

Вариант B (минимум, если PR должен остаться чисто рефакторингом): `loadPermissionGroup(user.getPermissions())` перед `findEntitiesSafe` в `PermissionService.findPermissionsForUser:488` — закрывает 4 эндпоинта user permissions, оставляет список twin class и `SpaceRoleService`.

### Fix #3 — docs (MAJOR), тем же PR
- `ai/archive/plans/TWINS-836-plan.md`: запись part 4 (DomainEntity, `DomainViewRestDTOMapper`, `IdentityProviderService`, фикс тёмной иконки, `loadStorages`); `:245` — batch-хук `afterCollect` описан через безопасный `storageService.load` («мягкая деградация») → исправить на `loadUnsafe` с указанием причины; пересчитать счётчики (`:4/:7` — «переаудит 2026-12-10», «мигрировано: 64»; `:229-235` — done 79 / ready 6 / partial 19 / audit 3 / blocked 4; `:246` — legacy=61; по аудиту панели после `e0d21f8ce` — done 80 / partial 18 / legacy 51; пересчёт — `Temp/speconly_audit.py`).
- `docs/conventions/load_method_pattern.md`: `:36-46` — реальная 4-аргументная сигнатура `load`; `loadUnsafe`; String-PK вариант (`loadI18nLocale`); правило «scheduler/`afterCollect` → только `loadUnsafe`» + пример; `:250-268` — примеры.
- `docs/architecture/service_secure_find_architecture.md:94-95` — сослаться на TWINS-970 и этот фикс как на прецеденты (`:69-75` — в follow-up по кэшу).

### Механика мержа
1. Влить `origin/main` в ветку (4 коммита, merge-tree — 0 конфликтов) → приходит TWINS-970; пересобрать и прогнать тесты.
2. Fix #1 (+ guard) + тест → fix #2 + тесты → fix #3.
3. Коммит `17b6198ca` «TWINS-965: work log APIs» — переименовать (если мерж не через squash).
4. В описании PR перечислить изменения поведения: `getCurrentPermissionSchema` (`PermissionService.java:271-283`; осознанное решение пользователя, описано в roadmap от 2026-12-14: убраны space-lookup и fallback-цепочка по BA *текущего пользователя*; теперь читается материализованный `twin.permission_schema_id` — та же схема, по которой работает `permission_check_mater`; `PERMISSION_SCHEMA_NOT_SPECIFIED` бросалось и раньше), тёмная иконка домена (`DomainService.updateDomainIcons:175-192` — раньше писалась в поля светлой), `loadStorages` (safe вместо EAGER).
5. Перед выкаткой на целевой env: `select count(*) from storage where domain_id is not null;` (объясняет, сработал бы BLOCKER) и `select count(*) from twin where permission_schema_id is null;` (риск `getCurrentPermissionSchema`; локально 0 из 2319).

---

## Quality Gates

- [x] Все выбранные эксперты высказались (5/5 отчётов получено, ни один не «пропал»)
- [x] Марина нашла контраргументы: против авторских утверждений (недостижимый fallback, поведение под видом рефакторинга) и против консенсуса панели (завышен ли BLOCKER при NULL-domain storage) — снят фактами B/C
- [x] Каждый эксперт прошёлся по своим antipatterns (Дмитрий — Spring-контекст/LAZY; Олег — CWE-863/288, OWASP A01; Виктор — N+1, отсутствие baseline; Марина — «refactor ≠ behavior change», недостижимый код; Игорь — doc drift, счётчики, долгосрочные зависимости)
- [x] Рекомендации конкретные: имена методов, строки, сигнатуры хука, SQL
- [x] У рисков есть mitigation (таблица ниже)
- [x] ≥2 веб-источников с URL (16 в списке)
- [x] Разногласия документированы (T1–T7: кто за что и почему)

---

## Синтез

### Ключевые выводы
1. **Ветка в текущем виде ломает scheduler очистки хранилищ** — и это уже второй случай того же класса за неделю (TWINS-970 на main). Мокированные тесты этого класса не видят; ловится только контекстным тестом или исполнением.
2. **Механика SpecOnly-миграции корректна** (§5-triple, `Fields.*` из Lombok — дрейфа имён нет, читатели transient-полей `DomainEntity` покрыты), но **последняя миля — хуки валидации — даёт N+1**: EAGER JOIN → per-entity safe load. Лечится в базе с zero-change.
3. **Три изменения поведения приехали под видом рефакторинга** (одно описано в roadmap, ни одно не покрыто тестом или пометкой в коммите); заявленный staged-фикс блокера утерян.

### Рекомендации

| Приоритет | Действие | Owner | Где |
|---|---|---|---|
| **MUST-1** | `loadStorageUnsafe` → `storageService.loadUnsafe` в `afterCollect`; per-task safe load оставить; javadoc хука; контекстный регрессионный тест | Автор ветки | `SchedulerAttachmentDeleteTaskRunner.java:68-75`, `AttachmentDeleteTaskService.java:57-62`, `SchedulerTaskRunner.java:127-137` |
| **MUST-2** | Хук `beforeValidateEntities` в `findEntities` + overrides `PermissionService`/`SpaceRoleService` (вариант A); либо вариант B осознанно | Автор ветки / cambium | `EntitySecureFindServiceImpl.java:113-114`, `EntitySecureFindService.java:27-39`, `PermissionService.java:120-125`, `SpaceRoleService.java:96-101` |
| **MUST-3** | Синхронизировать roadmap + `load_method_pattern.md` | Автор ветки | см. Fix #3 |
| SHOULD-1 | Явная проверка `storage.domainId` против `task.domainId` в `run()` | Автор ветки | `AttachmentDeleteTask.java:46-49` |
| SHOULD-2 | Тест на `getCurrentPermissionSchema`; тест на `updateDomainIcons`; изменения поведения — в описание PR и сообщения коммитов (в roadmap описано только первое) | Автор ветки | `PermissionService.java:271-283`, `DomainService.java:175-192` |
| SHOULD-3 | Замер числа SQL до/после по 2–3 регрессировавшим эндпоинтам | Виктор / Автор | `UserPermissionListController:59,83,109,133`, `TwinClassRestDTOMapper:245, 296-298` |
| SHOULD-4 | `DomainLocaleService.java:83` → `DOMAIN_LOCALE_UNKNOWN`; javadoc `DomainService.loadStorages:410-420` | Автор ветки | по касанию |
| FOLLOW-1 | Cache-hit без доменной проверки в `EntitySecureFindServiceImpl` (домен в ключе / re-check; `TwinClassService` → REQUEST; правка `service_secure_find_architecture.md:69-75`) — **до следующего батча roadmap** | Олег / cambium | `EntitySecureFindServiceImpl.java:148-189, 257-266` |
| FOLLOW-2 | Scheduler attachment-delete: `FOR UPDATE SKIP LOCKED`, индекс по `status`, attempt counter/dead-letter, алерт | Тимур / Автор | `AttachmentDeleteTaskRepository.java:15-16`, `SchedulerAttachmentDeleteTaskRunner.java:59-66` |
| FOLLOW-3 | `SpaceService.isEntityReadDenied → false` — домен через twin или исключение до экспозиции | Автор | `SpaceService` |
| FOLLOW-4 | `super.beforeCollectionConversion` в 6 из 7 мапперов; клубок `@Lazy`-циклов (11-классовый SCC, cycle detection фактически выключен) — архитектурное решение | Игорь / Автор | мапперы Batch D |
| FOLLOW-5 | Учётные данные БД из `CLAUDE.md` — в локальный секрет; в `CLAUDE.md` поправить версию стека («Spring Boot 3.5» → фактические 4.0.9, `core/build.gradle:13,87`) | Пользователь | `CLAUDE.md` |

### Риски и митигации

| Риск | Вероятность / эффект | Митигация |
|---|---|---|
| R1. `loadUnsafe` в batch-пути не проверяет домен storage | Низкая (задачи создаёт триггер из системных данных) / cross-domain удаление файла | SHOULD-1 guard + per-task safe load как fallback |
| R2. Хук в базе меняет путь всех `load*` (~100 сервисов) | Низкая / массовый эффект | Zero-change proof (overrides нет, default no-op), overrides под `afterRead`, интеграционные тесты в CI после мержа main |
| R3. `getCurrentPermissionSchema` на twin с NULL `permission_schema_id` | Низкая (поле `@Generated`) / ошибка вместо fallback | SQL-проверка на prod до выкатки, SHOULD-2 |
| R4. Слияние с `origin/main` (4 коммита, в т.ч. TWINS-970 и storage fixes) | Низкая / конфликт подходов | merge-tree 0 конфликтов; сверить с `loadTwinUnsafe` после слияния |
| R5. Scheduler без SKIP LOCKED/attempt counter | Средняя (pre-existing) / двойная обработка, зацикливание FAILED | FOLLOW-2 |
| R6. Cache-hit обходит доменную проверку (pre-existing) | Неизвестная / утечка данных между доменами при росте числа `load*` | FOLLOW-1 до следующего батча |
| R7. Потеря незакоммиченных фиксов (уже произошло: staged-фикс от 16.12 и batch D parts 1–2 отсутствуют в рабочем дереве) | Высокая / повторная работа, «фантомные» записи в заметках | Восстановить из IDEA Local History / транскриптов; коммитить исправления сразу после проверки; заметки — только про закоммиченное |

### Инсайты
- `catch (ServiceException)` — мёртвый код против исключений контейнера Spring. Это класс дефектов, невидимый для мокированных тестов и статического чтения: дважды за неделю (TWINS-970, TWINS-836). Дешёвое правило: **в хуках scheduler-потоков — только `loadUnsafe`**, закреплённое контекстным тестом.
- Уточнение условия срабатывания через `entityDomainId == null`-ветку превратило «падает всегда» в «падает при доменных storage» — и это изменило план проверки env, но не severity. Исполнение (repro) + чтение одной строки кода дали больше, чем пять независимых мнений.
- Base уже содержит нужный рычаг (`beforeValidateEntities`), но он подключён только к save-пути. Чтение пути N+1 лечится одной строкой в базе — при условии, что overrides нет (что и доказал grep).
- «Staged» ≠ «существует»: правка, лежавшая в индексе, исчезла при последующих манипуляциях с рабочим деревом. Записывать в заметки и roadmap нужно только закоммиченное.

### Неразрешённые разногласия
- **T4 (catch policy):** Олег/Виктор/Дмитрий — узкий catch + javadoc + тест; Марина — «широкий catch не повредит, если тест есть»; консенсус достигнут на узком, позиция Марины зафиксирована как допустимая альтернатива при наличии контекстного теста.
- **MUST-2 в этом PR или follow-up:** Игорь — «решение пользователя»; панель — за вариант A в этом PR.
- **P3 Виктора (замеры) как блокер:** Виктор настаивал на MAJOR; панель понизила до should-fix — процессный пункт, цифры снимаются после фикса #2.

### Финальные позиции
- **Марина «Скальпель»:** Ветка аккуратна механически и опасна в последней миле: хук scheduler'а и хуки валидации не рассчитаны на отсутствие ApiUser и на списки. Три must-fix — все дешёвые; возражение по severity BLOCKER'а снимаю при точной формулировке условия и SQL-проверке env. «Рефакторинг» с тремя изменениями поведения — это не рефакторинг, и PR-описание должно это сказать.
- **Дмитрий «Бин»:** `loadUnsafe` в batch + оставленный safe per-task load — правильная форма; `catch` не расширять без нужды, но закрепить контекстным тестом и javadoc. Хук в `findEntities` — чистое решение с zero-change proof; вариант B приемлем, если пользователь хочет удержать объём PR.
- **Игорь «Телескоп»:** Синхронизировать roadmap/docs тем же PR, пересчитать счётчики, зафиксировать правило scheduler-потоков в конвенции. Кэш base-класса — отдельный follow-up до следующего батча; клубок `@Lazy`-циклов — архитектурный долг, требующий решения, но не в этом PR.
- **Олег «Замок»:** SpecOnly + safe `load` усиливает deny-by-default — дизайн принимаю. Но `loadUnsafe` без доменной проверки в batch-пути требует явного guard'а и теста без request context. Cache-hit без re-check — CWE-863, чинить до следующих батчей.
- **Виктор «Секундомер»:** Регрессия производительности реальна и измерима: списки twin class и permissions пользователя с 2 SELECT ушли на сотни. Хук в `findEntities` возвращает батчинг; замеры до/после — в PR. Scheduler-фикс обязателен до мержа, TWINS-970 — тот же рецепт.
- **Алексей «Навигатор»** (модератор): MERGE WITH FIXES. Все три must-fix локальны, дёшевы и доказаны; после их внесения повторное ревью не требуется — достаточно зелёного контекстного теста MUST-1 и прогона тестов зоны после слияния main.

---

## Найденные проблемы в коде

| ID | Severity | Расположение | Проблема | Фикс |
|---|---|---|---|---|
| 1 | BLOCKER | `core/src/main/java/org/twins/core/featurer/scheduler/SchedulerAttachmentDeleteTaskRunner.java:68-75` → `AttachmentDeleteTaskService.java:57-62` | Безопасный `storageService.load` в scheduler-потоке: при storage с `domain_id IS NOT NULL` → `ScopeNotActiveException` (RuntimeException) → `catch (ServiceException)` не ловит → откат claim, задачи навсегда `NEED_START` | `loadStorageUnsafe` → `storageService.loadUnsafe`; тест |
| 2 | MAJOR | `core/src/main/java/org/twins/core/service/permission/PermissionService.java:120-125`; `:483-491`; `:466-473` | per-entity `loadPermissionGroup` в `validateEntity(afterRead)` → 1+P SELECT на `findPermissionsForUser` (4 эндпоинта) и на списке twin class (`TwinClassService.java:253-266`) | Хук `beforeValidateEntities` (база) + override |
| 3 | MAJOR | `core/src/main/java/org/twins/core/service/space/SpaceRoleService.java:96-101` | per-entity `loadTwinClass` в `isEntityReadDenied` → 1+D SELECT при холодном GLOBAL-кэше | Override хука `loadTwinClass(entities)` |
| 4 | MAJOR | `ai/archive/plans/TWINS-836-plan.md:4,7,229-235,246`; `docs/conventions/load_method_pattern.md:36-46, 250-268` | Документы описывают прежнее состояние (сигнатура, отсутствие `loadUnsafe`, счётчики, нет записи part 4) | Обновить тем же PR |
| 5 | MAJOR (follow-up) | `core/src/main/java/org/cambium/service/EntitySecureFindServiceImpl.java:148-159, 165-167, 257-266` | Cache-hit не повторяет доменную проверку; GLOBAL-ключ без домена (pre-existing) | Домен в ключе / re-check; `TwinClassService` → REQUEST |
| 6 | MINOR | `core/src/main/java/org/twins/core/featurer/scheduler/SchedulerTaskRunner.java:127-137` | Javadoc хука не фиксирует запрет safe load без ApiUser | Дополнить javadoc |
| 7 | MINOR | `core/src/main/java/org/twins/core/featurer/scheduler/tasks/AttachmentDeleteTask.java:46-49` | После batch-предзагрузки домен storage не проверяется ни разу в штатном пути | Явный guard `storage.domainId` vs `task.domainId` |
| 8 | MINOR | `core/src/main/java/org/twins/core/service/permission/PermissionService.java:271-283` | Поведение `getCurrentPermissionSchema` изменено (fallback-цепочка по BA текущего пользователя убрана; описано в roadmap 2026-12-14, но нет теста и пометки в коммите) | Тест + запись в PR |
| 9 | MINOR | `core/src/main/java/org/twins/core/service/domain/DomainService.java:175-192` | Скрытый багфикс: тёмная иконка ранее писалась в поля светлой (`:186-189`) — без теста и пометки | Тест + запись в PR |
| 10 | MINOR | `core/src/main/java/org/twins/core/service/domain/DomainService.java:410-420` | `loadStorages` сменил семантику (safe, deny-by-default) — javadoc не отражает | Javadoc |
| 11 | MINOR | `DomainLocaleService.java:83` | Неверный код ошибки | `DOMAIN_LOCALE_UNKNOWN` |
| 12 | MINOR | `core/src/main/java/org/twins/core/dao/attachment/AttachmentDeleteTaskRepository.java:15-16`; `SchedulerAttachmentDeleteTaskRunner.java:59-66` | Нет `FOR UPDATE SKIP LOCKED`, индекса по `status`, attempt counter (pre-existing) | FOLLOW-2 |
| 13 | NIT | 6 из 7 новых мапперов (Batch D) | `beforeCollectionConversion` не вызывает `super` | По касанию |
| 14 | NIT | `SpaceService.isEntityReadDenied` | Stub `→ false` | FOLLOW-3 |
| 15 | NIT | коммит `17b6198ca` | Подписан «TWINS-965: work log APIs» внутри ветки TWINS-836 | Переименовать / squash |

Проверено — **не** дефекты: `TwinEntity.permissionSchemaId` (`@Generated`, read-only, `TwinEntity.java:125-138`) валиден; `loadI18nLocale` по String-PK (`LocaleConverter` ↔ `I18nLocaleEntity`) консистентен; удаление `.setPermissionSchema(...)` из `BusinessAccountInitiator.init:34-47` безопасно; `DomainInitiator:89` — null IdP больше не NPE (колонка NOT NULL + FK); доменные мапперы иконок (`DomainViewRestDTOMapper`, `DomainViewPublicRestDTOMapper:27,51`) загружают иконки безопасно; stale-строковых ссылок на переименованные поля нет.

---

## Источники

- Spring Framework Reference — Bean Scopes (request scope, scoped proxies): https://docs.spring.io/spring-framework/reference/core/beans/factory-scopes.html
- Spring Framework Javadoc — `RequestContextHolder`: https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/context/request/RequestContextHolder.html
- Spring Data JPA Reference — Query Methods: https://docs.spring.io/spring-data/jpa/reference/repositories/query-methods-details.html
- Jakarta Persistence 3.2 API — `@JoinColumn` (`insertable`/`updatable`): https://jakarta.ee/specifications/persistence/3.2/apidocs/jakarta.persistence/jakarta/persistence/joincolumn
- Hibernate ORM User Guide: https://docs.hibernate.org/orm/6.6/userguide/html_single
- Hibernate Forum — mapping a column already mapped by `@ManyToOne` (`insertable=false, updatable=false`): https://discourse.hibernate.org/t/how-to-map-a-column-to-a-jpa-property-if-it-was-already-mapped-in-an-manytoone-association-when-using-hibernate/2013
- StackOverflow — `insertable=false, updatable=false` explained: https://stackoverflow.com/questions/3805584/please-explain-about-insertable-false-and-updatable-false-in-reference-to-the-jp
- mkyong — request scope: «No thread-bound request found»: https://mkyong.com/spring/spring-request-scope-error-no-thread-bound-request-found
- StackOverflow — scoped bean outside request: https://stackoverflow.com/questions/77447803/why-my-session-scope-bean-throws-no-thread-bound-request-found
- Vlad Mihalcea — IN-clause parameter padding: https://vladmihalcea.com/improve-statement-caching-efficiency-in-clause-parameter-padding
- Thorben Janssen — 5 common Hibernate mistakes that cause unexpected queries: https://thorben-janssen.com/5-common-hibernate-mistakes-that-cause-dozens-of-unexpected-queries
- N+1 in Spring Data JPA: https://dev.to/sadiul_hakim/understanding-and-solving-the-n1-problem-in-spring-data-jpa-2b6f
- Baeldung — Circular Dependencies in Spring: https://www.baeldung.com/circular-dependencies-in-spring
- Martin Fowler — ParallelChange: https://martinfowler.com/bliki/ParallelChange.html
- OWASP Top 10 — A01:2021 Broken Access Control: https://owasp.org/Top10/A01_2021-Broken_Access_Control/
- CWE-863 Incorrect Authorization: https://cwe.mitre.org/data/definitions/863.html ; CWE-288: https://cwe.mitre.org/data/definitions/288.html
