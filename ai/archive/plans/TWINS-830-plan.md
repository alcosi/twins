---
ticket: TWINS-830
title: Стратегия заполнения lastActivityAt без UPDATE на каждый запрос
---

## Проблема

Обновлять `last_activity_at` при каждом HTTP-запросе = лишняя нагрузка на БД.
Делать throttled UPDATE SQL даже без реального изменения данных = всё равно round-trip на каждый запрос.

## Предлагаемое решение: Java-side throttle по уже загруженной entity

`loadDBU()` уже делает SELECT и получает `DomainBusinessAccountUserEntity` с полем `lastActivityAt`.
Проверяем в Java, пора ли обновлять — UPDATE только раз в N минут.

### Код в ApiUserResolverService.loadDBU()

```java
DomainBusinessAccountUserEntity dbuEntity = domainBusinessAccountUserRepository
    .findByDomainIdAndBusinessAccountIdAndUserId(domainId, businessAccountId, userId);
if (dbuEntity == null)
    throw new ServiceException(ErrorCodeTwins.USER_UNKNOWN,
        "User[" + userId + "] is not registered in domain[" + domainId + "] or business account[" + businessAccountId + "]");
dbu
    .setDomain(dbuEntity.getDomain())
    .setBusinessAccount(dbuEntity.getBusinessAccount())
    .setUser(dbuEntity.getUser());

// UPDATE only once per throttle interval
if (dbuEntity.getLastActivityAt() == null
    || Duration.between(dbuEntity.getLastActivityAt().toInstant(), Instant.now()).toMinutes() >= 5) {
    domainBusinessAccountUserRepository.updateLastActivityAt(domainId, businessAccountId, userId);
}
```

### Код в репозитории

```java
@Modifying
@Query("UPDATE DomainBusinessAccountUserEntity e SET e.lastActivityAt = CURRENT_TIMESTAMP "
     + "WHERE e.id.userId = :userId AND e.id.domainId = :domainId AND e.id.businessAccountId = :businessAccountId")
void updateLastActivityAt(@Param("domainId") UUID domainId,
                          @Param("businessAccountId") UUID businessAccountId,
                          @Param("userId") UUID userId);
```

### Преимущества

- **SELECT уже есть** — бесплатный (нужен для loadDBU)
- **UPDATE ~1 раз в 5 мин** на активного пользователя, а не на каждый запрос
- **Нет лишних round-trip** — в 99% запросов только SELECT
- **Нет дополнительной инфраструктуры** (Redis, очереди)
- **Работает в кластере** — throttle на уровне данных (lastActivityAt из БД)

### Альтернативы (рассмотрены и отклонены)

| Подход | Минусы |
|--------|--------|
| Throttled SQL UPDATE на каждый запрос | Всё равно round-trip к БД на каждый HTTP-запрос |
| UPDATE на каждый запрос | N-кратная лишняя нагрузка |
| In-memory throttle (Map) | Не работает в кластере, OOM |
| Redis buffer + batch flush | Дополнительная инфраструктура |

### Настраиваемость

Интервал (5 мин) можно вынести в `application.properties`:
```properties
app.last-activity.throttle-interval=5m
```
и использовать `@Value` в сервисе вместо захардкоженного значения.
