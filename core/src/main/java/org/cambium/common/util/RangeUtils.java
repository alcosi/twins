package org.cambium.common.util;


import org.cambium.common.date.DataTimeRange;
import org.cambium.common.date.DateRange;
import org.cambium.common.math.IntegerRange;
import org.cambium.common.math.LongRange;

import java.sql.Timestamp;
import java.time.LocalDate;

public class RangeUtils {

    public static boolean isEmpty(IntegerRange range) {
        if (range == null) return true;
        return range.getFrom() == null && range.getTo() == null;
    }

    /**
     * Range intersection for configured-search narrowing: the latest {@code from} and the earliest
     * {@code to} win. Disjoint ranges keep the main range — the same soft-conflict convention as
     * {@link SetUtils#narrowSet} (a narrowing conflict resolves to the main range, never to an
     * empty one).
     */
    public static IntegerRange narrowIntegerRange(IntegerRange mainRange, IntegerRange narrowRange) {
        if (narrowRange == null)
            return mainRange;
        if (mainRange == null) // never adopt the caller's filter object by reference
            return narrowRange.copy();
        Integer from = mainRange.getFrom();
        if (narrowRange.getFrom() != null && (from == null || narrowRange.getFrom() > from))
            from = narrowRange.getFrom();
        Integer to = mainRange.getTo();
        if (narrowRange.getTo() != null && (to == null || narrowRange.getTo() < to))
            to = narrowRange.getTo();
        if (from != null && to != null && from > to)
            return mainRange;
        return new IntegerRange().setFrom(from).setTo(to);
    }

    /**
     * Long variant of {@link #narrowIntegerRange}.
     */
    public static LongRange narrowLongRange(LongRange mainRange, LongRange narrowRange) {
        if (narrowRange == null)
            return mainRange;
        if (mainRange == null) // never adopt the caller's filter object by reference
            return narrowRange.copy();
        Long from = mainRange.getFrom();
        if (narrowRange.getFrom() != null && (from == null || narrowRange.getFrom() > from))
            from = narrowRange.getFrom();
        Long to = mainRange.getTo();
        if (narrowRange.getTo() != null && (to == null || narrowRange.getTo() < to))
            to = narrowRange.getTo();
        if (from != null && to != null && from > to)
            return mainRange;
        return new LongRange().setFrom(from).setTo(to);
    }

    /**
     * Range intersection for configured-search narrowing: the latest {@code from} and the earliest
     * {@code to} win. Disjoint ranges keep the main range — the same soft-conflict convention as
     * {@link SetUtils#narrowSet} (a narrowing conflict resolves to the main range, never to an
     * empty one).
     */
    public static DataTimeRange narrowDataTimeRange(DataTimeRange mainRange, DataTimeRange narrowRange) {
        if (narrowRange == null)
            return mainRange;
        if (mainRange == null) // never adopt the caller's filter object by reference
            return narrowRange.copy();
        Timestamp from = mainRange.getFrom();
        if (narrowRange.getFrom() != null && (from == null || narrowRange.getFrom().after(from)))
            from = narrowRange.getFrom();
        Timestamp to = mainRange.getTo();
        if (narrowRange.getTo() != null && (to == null || narrowRange.getTo().before(to)))
            to = narrowRange.getTo();
        if (from != null && to != null && from.after(to))
            return mainRange;
        return new DataTimeRange().setFrom(from).setTo(to);
    }

    /**
     * Date-only variant of {@link #narrowDataTimeRange}: the latest {@code from} and the earliest
     * {@code to} win; disjoint ranges keep the main range (soft-conflict convention).
     */
    public static DateRange narrowDateRange(DateRange mainRange, DateRange narrowRange) {
        if (narrowRange == null)
            return mainRange;
        if (mainRange == null) // never adopt the caller's filter object by reference
            return narrowRange.copy();
        LocalDate from = mainRange.getFrom();
        if (narrowRange.getFrom() != null && (from == null || narrowRange.getFrom().isAfter(from)))
            from = narrowRange.getFrom();
        LocalDate to = mainRange.getTo();
        if (narrowRange.getTo() != null && (to == null || narrowRange.getTo().isBefore(to)))
            to = narrowRange.getTo();
        if (from != null && to != null && from.isAfter(to))
            return mainRange;
        return new DateRange().setFrom(from).setTo(to);
    }
}
