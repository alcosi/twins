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
     * (the main restriction still applies), narrow-only keys are added, colliding keys are
     * intersected value-wise via {@link SetUtils#narrowSet}. Null-safe on both sides.
     */
    public static <K, V> Map<K, Set<V>> narrowMapOfSets(Map<K, Set<V>> mainMap, Map<K, Set<V>> narrowMap) {
        if (isEmpty(narrowMap)) return mainMap;
        if (isEmpty(mainMap)) return narrowMap;
        Map<K, Set<V>> resultMap = new HashMap<>(mainMap);
        for (Map.Entry<K, Set<V>> entry : narrowMap.entrySet()) {
            K key = entry.getKey();
            resultMap.put(key, mainMap.containsKey(key) ? narrowSet(mainMap.get(key), entry.getValue()) : entry.getValue());
        }
        return resultMap;
    }
    
    public static <K> Map<K, Boolean> narrowMapOfBooleans(Map<K, Boolean> mainMap, Map<K, Boolean> narrowMap, Boolean mainMapPassFlag) {
        if (MapUtils.isNotEmpty(mainMap) && MapUtils.isNotEmpty(narrowMap)) {
            Map<K, Boolean> narrowedMap = new HashMap<>();
            Set<K> narrowedSet = narrowSet(mainMap.keySet(), narrowMap.keySet());
            for (var twinClassId : narrowedSet) {
                if (mainMap.get(twinClassId) && mainMapPassFlag.equals(narrowMap.get(twinClassId))) { //if main has pass flag, then we can narrow it
                    narrowedMap.put(twinClassId, false);
                } else {
                    narrowedMap.put(twinClassId, mainMap.get(twinClassId));
                }
            }
            return narrowedMap;
        } else if (MapUtils.isEmpty(mainMap)) {
            return narrowMap;
        } else {
            return mainMap;
        }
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

    public static <T, V> void safeAdd(Map<T, Set<V>> map, T key, V element) {
        if (element == null || key == null || map == null)
            return;
        map.computeIfAbsent(key, k -> new HashSet<>()).add(element);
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
