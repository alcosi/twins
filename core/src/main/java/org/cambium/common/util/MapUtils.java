package org.cambium.common.util;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.cambium.common.util.SetUtils.narrowSet;

public class MapUtils extends org.apache.commons.collections.MapUtils {
    public static <K, T> T pullAny(Map<K, T> map) {
        if (isEmpty(map))
            return null;
        Map.Entry<K, T> entry = map.entrySet().iterator().next();
        T ret = entry.getValue();
        map.remove(entry.getKey());
        return ret;
    }

    /**
     * Narrows a link-filter style map: restriction only, never extension. Main-only keys are kept
     * (the main restriction still applies); narrow-only keys are added only when
     * {@code addNarrowOnlyKeys} — valid for AND-keyed maps (AllOf/NoAllOf: one more AND-ed
     * predicate is a restriction), while for OR-keyed maps (AnyOf/NoAnyOf) a new key is a new OR
     * alternative and would widen the result. Colliding keys are merged value-wise: intersected via
     * {@link SetUtils#narrowSet} for include maps, unioned for exclude maps
     * ({@code excludeValues}) — intersecting exclusions would silently drop some of them.
     * Null-safe on both sides. The result never shares mutable sets with the narrow map (the
     * caller's filter object may be reused downstream).
     */
    public static <K, V> Map<K, Set<V>> narrowMapOfSets(Map<K, Set<V>> mainMap, Map<K, Set<V>> narrowMap, boolean addNarrowOnlyKeys, boolean excludeValues) {
        if (isEmpty(narrowMap)) return mainMap;
        if (isEmpty(mainMap)) return copyMapOfSets(narrowMap);
        Map<K, Set<V>> resultMap = copyMapOfSets(mainMap);
        for (Map.Entry<K, Set<V>> entry : narrowMap.entrySet()) {
            K key = entry.getKey();
            if (mainMap.containsKey(key))
                resultMap.put(key, excludeValues
                        ? mergeExcludeLinkValues(mainMap.get(key), entry.getValue())
                        : narrowSet(mainMap.get(key), entry.getValue(), false));
            else if (addNarrowOnlyKeys)
                resultMap.put(key, entry.getValue() == null ? null : new HashSet<>(entry.getValue()));
        }
        return resultMap;
    }

    /**
     * Exclude link-map value merge: an empty value set is a wildcard ("no such link at all") — the
     * strongest exclusion, it must win the merge; otherwise the excluded ids are unioned.
     */
    private static <V> Set<V> mergeExcludeLinkValues(Set<V> mainValue, Set<V> narrowValue) {
        if (mainValue == null || mainValue.isEmpty() || narrowValue == null || narrowValue.isEmpty())
            return new HashSet<>();
        Set<V> unionSet = new HashSet<>(mainValue);
        unionSet.addAll(narrowValue);
        return unionSet;
    }

    private static <K, V> Map<K, Set<V>> copyMapOfSets(Map<K, Set<V>> map) {
        Map<K, Set<V>> copy = new HashMap<>();
        for (Map.Entry<K, Set<V>> entry : map.entrySet())
            copy.put(entry.getKey(), entry.getValue() == null ? null : new HashSet<>(entry.getValue()));
        return copy;
    }

    public static <K> Map<K, Boolean> narrowMapOfBooleans(Map<K, Boolean> mainMap, Map<K, Boolean> narrowMap, Boolean mainMapPassFlag) {
        if (MapUtils.isNotEmpty(mainMap) && MapUtils.isNotEmpty(narrowMap)) {
            Map<K, Boolean> narrowedMap = new HashMap<>();
            Set<K> narrowedSet = narrowSet(mainMap.keySet(), narrowMap.keySet(), false);
            for (var key : narrowedSet) {
                boolean mainFlag = Boolean.TRUE.equals(mainMap.get(key));
                if (mainFlag && mainMapPassFlag.equals(narrowMap.get(key))) { //if main has pass flag, then we can narrow it
                    narrowedMap.put(key, false);
                } else {
                    narrowedMap.put(key, mainFlag);
                }
            }
            return narrowedMap;
        } else if (MapUtils.isEmpty(mainMap)) {
            return narrowMap == null ? null : new HashMap<>(narrowMap); // never adopt the caller's filter object by reference
        } else {
            return mainMap;
        }
    }

    /**
     * Narrows an exclude-semantics Boolean map (e.g. twinClassIdExcludeMap): exclusions can only be
     * added, never removed — the keys are unioned (dropping a main-only key would silently drop its
     * exclusion and widen the result), and on a colliding key the wider exclusion scope wins
     * (true = exclude the class with its extends hierarchy). Null-safe on both sides; the narrow
     * map is never adopted by reference.
     */
    public static <K> Map<K, Boolean> narrowExcludeMapOfBooleans(Map<K, Boolean> mainMap, Map<K, Boolean> narrowMap) {
        if (isEmpty(narrowMap)) return mainMap;
        if (isEmpty(mainMap)) return new HashMap<>(narrowMap);
        Map<K, Boolean> resultMap = new HashMap<>(mainMap);
        for (Map.Entry<K, Boolean> entry : narrowMap.entrySet()) {
            if (entry.getValue() == null) continue;
            resultMap.merge(entry.getKey(), entry.getValue(), (mainFlag, narrowFlag) -> Boolean.TRUE.equals(mainFlag) || Boolean.TRUE.equals(narrowFlag));
        }
        return resultMap;
    }

    public static int sizeOf(Map<?, ?> map) {
        if (map == null) return 0;
        return map.size();
    }

    public static boolean areEqual(Map<String, String> first, Map<String, String> second) {
        if (first == second && first == null)
            return true;
        if (sizeOf(first) != sizeOf(second)) {
            return false;
        }
        return first.entrySet().stream()
                .allMatch(e -> e.getValue().equals(second.get(e.getKey())));
    }

    public static <T, V> Map<T, Set<V>> safeSetAdd(Map<T, Set<V>> map, T key, V element) {
        if (element == null || key == null)
            return null;
        if (map == null)
            map = new HashMap<>();
        map.computeIfAbsent(key, k -> new HashSet<>()).add(element);
        return map;
    }

    public static <T, V> Map<T, V> safeAdd(Map<T, V> map, T key, V element) {
        if (element == null || key == null)
            return map;
        if (map == null)
            map = new HashMap<>();
        map.putIfAbsent(key, element);
        return map;
    }

    public static String canonical(Map<String, String> map) {
        if (MapUtils.isEmpty(map)) return "";
        return map.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("&"));
    }
}
