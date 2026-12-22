---
name: TWINS-830 materialized domain_business_account_user
description: Создана materialized-таблица domain_business_account_user, JPA entity, repository, миграция в backlog
type: project
---

## Суть изменения (TWINS-830)

Создана таблица `domain_business_account_user` для материализации связи User ↔ Domain ↔ BusinessAccount.
Раньше связь вычислялась динамически через JOIN трёх таблиц: `domain_user`, `domain_business_account`, `business_account_user`.

**Why:** Каждый запрос к `ApiUserResolverService.loadDBU()` делал сложный JOIN. Materialized-таблица позволяет получать связь за один SELECT по PK.

**How to apply:** Это backlog-миграция (`V1.4.xx.01__TWINS-831_domain_business_account_user.sql`), ещё не в основных миграциях.

## Структура таблицы

- **PK:** составной `(user_id, domain_id, business_account_id)` — естественный бизнес-ключ, без суррогатного `id`
- **FK с CASCADE DELETE:** `domain_user_id`, `domain_business_account_id`, `business_account_user_id` — автоматическое удаление при удалении из исходных таблиц
- **Денормализованные колонки:** `user_id`, `domain_id`, `business_account_id` для удобства запросов
- **Доп. колонки:** `last_login_at`, `created_at`

## Защита от ручного редактирования

По паттерну `user_group_footprint_map`:
- `before_insert_wrapper` — проверяет `current_setting('app.domain_business_account_user_insert') = 'on'`, иначе RAISE EXCEPTION
- `before_update_wrapper` — полностью запрещает UPDATE
- Insert-процедуры устанавливают флаг через `set_config` перед INSERT

## Триггеры

Следуют конвенции `docs/conventions/db_trigger_functions_convention.md`:
- **Wrapper-функции** на каждую таблицу/операцию: `{table}_after_{operation}_wrapper`
- **Хранимые процедуры** с неймингом `<entity>_<action>`: `domain_business_account_user_insert_by_domain_user` и т.д.
- **Before-update** на `domain_user` и `business_account_user` — запрещают менять ключевые поля (user_id, domain_id / business_account_id)
- DELETE не нужен — FK CASCADE

## Java-код

- `DomainBusinessAccountUserEntity` — `@IdClass(DomainBusinessAccountUserEntity.Pk.class)`, EAGER-связи на `user`, `domain`, `businessAccount`; LAZY на `domainUser`, `domainBusinessAccount`, `businessAccountUser`
- `DomainBusinessAccountUserRepository` — `CrudRepository` + `JpaSpecificationExecutor`
- `ApiUserResolverService` — переписан: вместо `userRepository.findDBU_ByUserIdAndBusinessAccountIdAndDomainId()` использует `domainBusinessAccountUserRepository.findByDomainIdAndBusinessAccountIdAndUserId()`
- `DomainBusinessAccountUserId.java` (`@Embeddable`) был удалён — перешли на `@IdClass`

## Статус

- Миграция в backlog: `core/src/main/resources/db/migration_backlog/V1.4.xx.01__TWINS-831_domain_business_account_user.sql`
- Java-код создан, интегрирован в `ApiUserResolverService`
- Метод `findDBU_ByUserIdAndBusinessAccountIdAndDomainId` в `UserRepository` пока не удалён
