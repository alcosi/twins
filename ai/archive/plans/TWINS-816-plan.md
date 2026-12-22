# Kit v5 — Спецификация для переписывания

**Цель:** Переписать `Kit<E,K>` с `implements Collection<E>` + dual storage на `implements Iterable<E>` + LinkedHashMap как единственное хранилище (composition).

**Принцип:** Минимальная миграция — сохранить имена методов (`getCollection`, `getList`, `getMap`), изменить только внутреннюю реализацию.

---

## 1. DuplicateKeyMode

**Файл:** `core/src/main/java/org/cambium/common/kit/DuplicateKeyMode.java`

Переименовать `SILENT` → `IGNORE`:

```java
package org.cambium.common.kit;

public enum DuplicateKeyMode {
    IGNORE,    // было SILENT — молча игнорировать дубликат, хранить первый
    REPLACE,   // заменить существующий элемент новым
    THROW      // выбросить IllegalStateException
}
```

**Глобальный поиск-замена:** `DuplicateKeyMode.SILENT` → `DuplicateKeyMode.IGNORE` по всей кодовой базе (включая тесты).

---

## 2. Kit<E,K> — полный rewrite

**Файл:** `core/src/main/java/org/cambium/common/kit/Kit.java`

### 2.1. Сигнатура класса

```java
public class Kit<E, K> implements Iterable<E> {
```

### 2.2. Поля

```java
protected LinkedHashMap<K, E> map;
protected TreeMap<String, E> caseInsensitiveMap;
protected final Function<? super E, ? extends K> functionGetId;
protected final DuplicateKeyMode duplicateKeyMode;
```

**Убрано:** `protected Collection<E> collection;` — больше не существует.

### 2.3. EMPTY — immutable singleton

```java
@SuppressWarnings({"unchecked", "rawtypes"})
public static final Kit EMPTY = new Kit(Collections.emptyList(), e -> null) {
    @Override public boolean add(Object e) { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
    @Override public boolean addAll(Collection c) { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
    @Override public boolean remove(Object o) { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
    @Override public boolean removeAll(Collection c) { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
    @Override public boolean retainAll(Collection c) { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
    @Override public void clear() { throw new UnsupportedOperationException("Kit.EMPTY is immutable"); }
};
```

**Без изменений** — те же 6 override. Map внутри пустой, поэтому итератор вернёт пустой.

### 2.4. Конструкторы

```java
public Kit(Collection<E> collection, Function<? super E, ? extends K> functionGetId) {
    this(collection, functionGetId, DuplicateKeyMode.IGNORE);
}

public Kit(Collection<E> collection, Function<? super E, ? extends K> functionGetId, DuplicateKeyMode duplicateKeyMode) {
    this.functionGetId = functionGetId;
    this.duplicateKeyMode = duplicateKeyMode != null ? duplicateKeyMode : DuplicateKeyMode.IGNORE;
    if (collection != null && !collection.isEmpty()) {
        map = new LinkedHashMap<>(collection.size() * 4 / 3 + 1);
        for (E e : collection) {
            K key = functionGetId.apply(e);
            E existing = map.get(key);
            if (existing == null) {
                map.put(key, e);
            } else {
                switch (this.duplicateKeyMode) {
                    case REPLACE -> map.put(key, e);
                    case THROW -> {
                        if (existing != e && !existing.equals(e))
                            throw new IllegalStateException(
                                "Kit already contains entry with key " + key
                                    + ", existing: " + existing + ", new: " + e);
                    }
                    default -> {} // IGNORE — keep first
                }
            }
        }
    }
}

public Kit(Function<? super E, ? extends K> functionGetId) {
    this(functionGetId, DuplicateKeyMode.IGNORE);
}

public Kit(Function<? super E, ? extends K> functionGetId, DuplicateKeyMode duplicateKeyMode) {
    this.functionGetId = functionGetId;
    this.duplicateKeyMode = duplicateKeyMode != null ? duplicateKeyMode : DuplicateKeyMode.IGNORE;
}
```

**Изменения:**
- Вместо сохранения external collection в поле — сразу заполняем map
- map создаётся eagerly при наличии initial collection
- THROW проверка выполняется в конструкторе (как в текущем коде)

### 2.5. emptyKit()

```java
@SuppressWarnings("unchecked")
public static <E, K> Kit<E, K> emptyKit() {
    return (Kit<E, K>) EMPTY;
}
```

Без изменений.

### 2.6. getCollection()

```java
public Collection<E> getCollection() {
    if (map == null || map.isEmpty())
        return Collections.emptyList();
    return Collections.unmodifiableCollection(map.values());
}
```

**Имя сохранено** для минимизации миграции. Возвращает **unmodifiable view** — caller не может мутировать Kit через эту коллекцию.

### 2.7. getList()

```java
public List<E> getList() {
    if (map == null || map.isEmpty())
        return Collections.emptyList();
    return new ArrayList<>(map.values());
}
```

Возвращает **новый ArrayList** (копию). O(N). Caller может мутировать копию без влияния на Kit.

### 2.8. add(E e)

```java
public boolean add(E e) {
    if (map == null)
        map = new LinkedHashMap<>();
    K key = functionGetId.apply(e);
    E existing = map.get(key);
    if (existing != null) {
        if (existing == e)
            return false;
        switch (duplicateKeyMode) {
            case REPLACE -> { map.put(key, e); caseInsensitiveMap = null; return true; }
            case THROW -> {
                if (!existing.equals(e))
                    throw new IllegalStateException(
                        "Kit already contains entry with key " + key
                            + ", existing: " + existing + ", new: " + e);
                return false;
            }
            default -> { return false; } // IGNORE — keep first, don't add
        }
    }
    map.put(key, e);
    caseInsensitiveMap = null;
    return true;
}
```

**Ключевые отличия от текущего add():**
- Нет `if (map == null && !isEmpty()) getMap()` — map всегда актуальна
- Нет `collection.add(e)` — только map
- IGNORE: `return false` — элемент НЕ добавляется (в текущем Kit он добавлялся в collection, что было багом — size()=2 при одном ключе)
- REPLACE: `return true` — заменён (в текущем коде `collection.add(e)` тоже вызывался, увеличивая size)

### 2.9. addAll(Collection<? extends E> c)

```java
public boolean addAll(Collection<? extends E> c) {
    boolean modified = false;
    for (E e : c) {
        if (add(e))
            modified = true;
    }
    return modified;
}
```

Без изменений — делегирует к add().

### 2.10. getMap()

```java
public Map<K, E> getMap() {
    if (map == null)
        return Collections.emptyMap();
    return map;
}
```

**Упрощение:** map всегда готова, нет lazy build. Просто возвращает поле.

### 2.11. containsKey(K key)

```java
public boolean containsKey(K key) {
    if (map == null)
        return false;
    return map.containsKey(key);
}
```

Без lazy build — map всегда актуальна.

### 2.12. containsKeyIgnoreCase(K key)

```java
public boolean containsKeyIgnoreCase(K key) {
    if (map == null || key == null)
        return false;
    if (!(key instanceof String))
        return map.containsKey(key);
    String searchKey = (String) key;
    if (caseInsensitiveMap == null) {
        caseInsensitiveMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (Map.Entry<K, E> entry : map.entrySet()) {
            if (entry.getKey() instanceof String)
                caseInsensitiveMap.put((String) entry.getKey(), entry.getValue());
        }
    }
    return caseInsensitiveMap.containsKey(searchKey);
}
```

Без изменений — та же логика, но итерация по `map.entrySet()` вместо отдельного map.

### 2.13. get(K key) / getSafe(K key)

```java
public E get(K key) {
    if (map == null)
        return null;
    return map.get(key);
}

public E getSafe(K key) throws ServiceException {
    E entry = get(key);
    if (entry == null)
        throw new ServiceException(ErrorCodeCommon.UUID_UNKNOWN, "Kit does not contain entry with key {}", key);
    return entry;
}
```

Без изменений (кроме убранного `getMap()` вызова).

### 2.14. getIdSet() / getIdSetSafe()

```java
public Set<K> getIdSet() {
    if (map == null)
        return Collections.emptySet();
    return map.keySet();
}

public Set<K> getIdSetSafe() {
    return getIdSet();
}
```

Упрощение — прямое обращение к map.

### 2.15. remove(Object o)

```java
public boolean remove(Object o) {
    if (map == null)
        return false;
    try {
        @SuppressWarnings("unchecked")
        K key = functionGetId.apply((E) o);
        boolean removed = map.remove(key) != null;
        if (removed)
            caseInsensitiveMap = null;
        return removed;
    } catch (ClassCastException ignored) {
        return false;
    }
}
```

**Важно:** Возвращает `boolean` (как раньше), а НЕ `E` (как Map.remove()). Это Kit's собственный метод — не от Collection и не от Map.

### 2.16. contains(Object o)

```java
public boolean contains(Object o) {
    return map != null && map.containsValue(o);
}
```

O(N), как и раньше (ArrayList.contains тоже O(N)).

### 2.17. containsAll(Collection<?> c)

```java
public boolean containsAll(Collection<?> c) {
    if (map == null)
        return c.isEmpty();
    for (Object o : c) {
        if (!map.containsValue(o))
            return false;
    }
    return true;
}
```

**Примечание:** Не используется в рабочем коде (только в EMPTY override). Оставлена для совместимости.

### 2.18. removeAll(Collection<?> c)

```java
public boolean removeAll(Collection<?> c) {
    if (map == null)
        return false;
    boolean modified = false;
    for (Object o : c) {
        try {
            @SuppressWarnings("unchecked")
            K key = functionGetId.apply((E) o);
            if (map.remove(key) != null)
                modified = true;
        } catch (ClassCastException ignored) {
        }
    }
    if (modified)
        caseInsensitiveMap = null;
    return modified;
}
```

### 2.19. retainAll(Collection<?> c)

```java
public boolean retainAll(Collection<?> c) {
    if (map == null)
        return false;
    boolean modified = false;
    Iterator<Map.Entry<K, E>> it = map.entrySet().iterator();
    while (it.hasNext()) {
        Map.Entry<K, E> entry = it.next();
        if (!c.contains(entry.getValue())) {
            it.remove();
            modified = true;
        }
    }
    if (modified)
        caseInsensitiveMap = null;
    return modified;
}
```

**Примечание:** Не используется в рабочем коде. Оставлена для совместимости.

### 2.20. clear()

```java
public void clear() {
    if (map != null)
        map.clear();
    caseInsensitiveMap = null;
}
```

### 2.21. size() / isEmpty() / isNotEmpty()

```java
public int size() {
    return map == null ? 0 : map.size();
}

public boolean isEmpty() {
    return map == null || map.isEmpty();
}

public boolean isNotEmpty() {
    return !isEmpty();
}
```

### 2.22. iterator()

```java
@Override
public Iterator<E> iterator() {
    return new KitIterator();
}
```

### 2.23. KitIterator (внутренний класс)

```java
private class KitIterator implements Iterator<E> {
    Iterator<E> mapIterator = map != null ? map.values().iterator() : Collections.emptyIterator();
    E currentItem;

    @Override
    public boolean hasNext() {
        return mapIterator.hasNext();
    }

    @Override
    public E next() {
        currentItem = mapIterator.next();
        return currentItem;
    }

    @Override
    public void remove() {
        mapIterator.remove();
        if (currentItem != null)
            caseInsensitiveMap = null;
    }

    @Override
    public void forEachRemaining(Consumer<? super E> action) {
        mapIterator.forEachRemaining(action);
    }
}
```

**Почему custom iterator, а не просто `map.values().iterator()`:**
- Нужно инвалидировать `caseInsensitiveMap` при `remove()` через итератор
- Это сохраняет поведение текущего KitIterator

### 2.24. toArray()

```java
@Override
public Object[] toArray() {
    return map != null ? map.values().toArray() : new Object[0];
}

@Override
public <T> T[] toArray(T[] a) {
    if (map != null)
        return map.values().toArray(a);
    if (a.length > 0)
        a[0] = null;
    return a;
}
```

### 2.25. toString()

```java
@Override
public String toString() {
    return "size = " + (map != null ? map.size() : "0");
}
```

### 2.26. getDuplicateKeyMode()

```java
public DuplicateKeyMode getDuplicateKeyMode() {
    return duplicateKeyMode;
}
```

---

## 3. KitGrouped — точечные изменения

**Файл:** `core/src/main/java/org/cambium/common/kit/KitGrouped.java`

### 3.1. Строка 59: `for (E entity : collection)` → `for (E entity : this)`

Поле `collection` больше не существует. Kit implements Iterable<E>, поэтому итерация через `this` работает.

```java
public Map<GK, List<E>> getGroupedMap() {
    if (groupedMap != null)
        return groupedMap;
    if (isEmpty() || functionGetGroupingId == null)
        return Collections.emptyMap();
    groupedMap = new HashMap<>();
    for (E entity : this) {  // было: for (E entity : collection)
        GK groupingId = functionGetGroupingId.apply(entity);
        groupedMap.computeIfAbsent(groupingId, k -> new ArrayList<>());
        groupedMap.get(groupingId).add(entity);
    }
    return groupedMap;
}
```

### 3.2. DuplicateKeyMode.SILENT → DuplicateKeyMode.IGNORE

Если SILENT ещё не переименован — заменить во всех конструкторах.

---

## 4. KitGroupedObj — без изменений

**Файл:** `core/src/main/java/org/cambium/common/kit/KitGroupedObj.java`

Не обращается к `collection` напрямую. Наследует KitGrouped, который будет обновлён. Если SILENT не переименован — заменить на IGNORE.

---

## 5. FieldRulesApplyResult — без изменений

**Файл:** `core/src/domain/field/rule/FieldRulesApplyResult.java`

Не обращается к полям Kit напрямую. Работает через API Kit.

---

## 6. KitTest — обновление

**Файл:** `core/src/test/java/org/cambium/common/kit/KitTest.java`

### 6.1. DuplicateKeyMode.SILENT → DuplicateKeyMode.IGNORE

Глобальная замена в тесте.

### 6.2. Тест `testAddDuplicateKeySilentKeepsFirst`

**Критическое изменение контракта:** с одним хранилищем (map), при IGNORE mode второй элемент НЕ добавляется. `size() == 1`, а не 2.

```java
@Test
public void testAddDuplicateKeyIgnoreKeepsFirst() {  // переименовать
    UUID uuid = id();
    var first = new EntityStub(uuid, "first");
    var second = new EntityStub(uuid, "second");
    Kit<EntityStub, UUID> kit = new Kit<>(EntityStub::getId, DuplicateKeyMode.IGNORE);
    kit.add(first);
    kit.add(second);
    assertEquals(first, kit.get(uuid));  // первый сохранён
    assertEquals(1, kit.size());          // было 2, стало 1 — map хранит уникальные ключи
}
```

### 6.3. Тест `testDuplicateSilentViaInitialCollection` → `testDuplicateIgnoreViaInitialCollection`

```java
@Test
public void testDuplicateIgnoreViaInitialCollection() {
    UUID uuid = id();
    var first = new EntityStub(uuid, "first");
    var second = new EntityStub(uuid, "second");
    Kit<EntityStub, UUID> kit = new Kit<>(Arrays.asList(first, second), EntityStub::getId);
    assertEquals(first, kit.get(uuid));
    assertEquals(1, kit.size());  // было: без проверки size, добавить assertEquals(1, kit.size())
}
```

### 6.4. Название класса `DuplicateKeySilent` → `DuplicateKeyIgnore`

### 6.5. Остальные тесты — без изменений

Все остальные тесты (AddAndGet, DuplicateKeyReplace, DuplicateKeyThrow, AddAllTests, RemoveTests, ToArrayTests, ContainsKeyTests, EmptyKitTests, IteratorTests, IdSetTests) должны работать без изменений.

---

## 7. Чек-лист для реализующего агента

### Обязательные шаги:
1. [ ] Переименовать `DuplicateKeyMode.SILENT` → `IGNORE` в enum и по всей кодовой базе
2. [ ] Переписать `Kit.java` по спецификации выше
3. [ ] Обновить `KitGrouped.java` — строка 59: `collection` → `this`
4. [ ] Обновить `KitTest.java` — контракты IGNORE, переименования
5. [ ] Запустить тесты: `./gradlew test --tests "org.cambium.common.kit.KitTest"`
6. [ ] Проверить компиляцию: `./gradlew build`

### Проверка после реализации:
7. [ ] grep `collection` в Kit.java — поле не должно существовать
8. [ ] grep `implements Collection` — должен быть `implements Iterable`
9. [ ] grep `DuplicateKeyMode.SILENT` — ни одного вхождения
10. [ ] grep `\.collection\b` в KitGrouped — ни одного вхождения

### Опциональные улучшения (не блокируют):
- Добавить `transient` на `caseInsensitiveMap` для сериализации
- JMH-бенчмарк v1 vs v5 для baseline

---

## 8. Что НЕ меняется

- **Сигнатуры конструкторов** — те же 4 конструктора
- **Имена методов:** getCollection, getList, getMap, add, addAll, remove, get, getSafe, containsKey, containsKeyIgnoreCase, getIdSet, getIdSetSafe, size, isEmpty, isNotEmpty, clear, iterator, toArray, contains, containsAll, removeAll, retainAll, toString, getDuplicateKeyMode, emptyKit
- **Kit.EMPTY** — те же 6 override
- **KitGrouped / KitGroupedObj** — только строка 59 в KitGrouped
- **FieldRulesApplyResult** — без изменений
- **Все 188 файлов-потребителей Kit** — без изменений (getCollection() сохранён)
