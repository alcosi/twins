package org.cambium.common.util;

import org.cambium.common.kit.Kit;
import org.cambium.common.kit.KitGrouped;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class KitUtils {
    public static boolean isEmpty(Kit<?, ?> kit) {
        return kit == null || kit.isEmpty();
    }

    public static boolean isNotEmpty(Kit<?, ?> kit) {
        return kit != null && kit.isNotEmpty();
    }

    /**
     * Links the chain (cascade) relations inside a flat kit of rows and returns the roots-only
     * kit. Every row with a non-null parent id is linked onto its parent row through the chain
     * setter (chain semantics: at most one nested row per parent - the caller must guarantee
     * that, e.g. with a unique constraint on the parent column); rows with a null parent id
     * become the roots. Rows whose parent id is not present in the kit stay unlinked and are
     * not included into the roots.
     */
    public static <T> Kit<T, UUID> toChainRootsKit(Kit<T, UUID> kit,
                                                   Function<T, UUID> functionGetId,
                                                   Function<T, UUID> functionGetParentId,
                                                   BiConsumer<T, T> functionSetChain,
                                                   BiConsumer<T, T> functionSetParent) {
        if (isEmpty(kit))
            return Kit.emptyKit();
        Map<UUID, T> chainByParentId = new HashMap<>();
        for (T row : kit.getCollection()) {
            UUID parentId = functionGetParentId.apply(row);
            if (parentId != null)
                chainByParentId.put(parentId, row);
        }
        List<T> roots = new ArrayList<>();
        for (T row : kit.getCollection()) {
            T chain = chainByParentId.get(functionGetId.apply(row));
            functionSetChain.accept(row, chain);
            if (chain != null)
                functionSetParent.accept(chain, row);
            if (functionGetParentId.apply(row) == null)
                roots.add(row);
        }
        return new Kit<>(roots, functionGetId);
    }

    /**
     * Collects the elements of the kits carried by the given src objects into one flat list:
     * for every src the kit is resolved through the getter and its items (if any) are appended.
     * Null-safe: null srcs, null kits and empty kits contribute nothing. Callers normally feed
     * disjoint per-owner kits, so duplicates are not expected and not filtered.
     */
    public static <S, E, K> List<E> collectKitItems(Collection<S> srcCollection, Function<S, Kit<E, K>> functionGetKit) {
        List<E> result = new ArrayList<>();
        for (S src : srcCollection) {
            Kit<E, K> kit = src == null ? null : functionGetKit.apply(src);
            if (isNotEmpty(kit))
                result.addAll(kit.getCollection());
        }
        return result;
    }

    public static <E, K, GK, GE> KitGrouped<E, K, GK> createNeedLoadGrouped(
            Collection<E> srcCollection, Function<? super E, ? extends K> functionGetId,
            Function<? super E, ? extends GK> functionGetGroupingId,
            Function<? super E, ? extends GE> functionGetGroupingObject) {
        KitGrouped<E, K, GK> needLoad = null;
        for (var item : srcCollection) {
            if (functionGetGroupingObject.apply(item) == null && functionGetGroupingId.apply(item) != null) {
                if (needLoad == null)
                    needLoad = new KitGrouped<>(functionGetId, functionGetGroupingId);
                needLoad.add(item);
            }
        }
        return needLoad;
    }

    /**
     * Null-safe kit lookup: null when the kit is null / empty or the key is null.
     */
    public static <K, E> E getOrNull(Kit<E, K> kit, K key) {
        if (key == null || isEmpty(kit)) return null;
        return kit.get(key);
    }

    /**
     * Null-safe lookup in a kit reached through its owner: null when the owner is null, it carries no kit
     * (null / empty) or the key is null.
     */
    public static <S, E, K> E getOrNull(S src, Function<S, Kit<E, K>> functionGetKit, K key) {
        return src == null ? null : getOrNull(functionGetKit.apply(src), key);
    }
}
