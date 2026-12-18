package org.twins.core.domain;

import lombok.Data;
import org.cambium.common.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

@Data
public class TwinFieldFilter {
    /**
     * Conjunctive Normal Form:
     * AND over OR-clauses.
     */
    private List<TwinFieldClause> clauses;

    public TwinFieldFilter addClause(TwinFieldClause clause) {
        clauses = CollectionUtils.safeAdd(clauses, clause);
        return this;
    }

    public boolean isEmpty() {
        return clauses == null || clauses.isEmpty();
    }

    /**
     * Configured-search narrowing: the narrow clauses are appended to the main filter (CNF —
     * AND over OR-clauses, so appending is a pure restriction). Null-safe on both sides; the
     * narrow filter is never adopted by reference (the caller's filter object may be reused
     * downstream).
     */
    public static TwinFieldFilter narrow(TwinFieldFilter mainFilter, TwinFieldFilter narrowFilter) {
        if (narrowFilter == null || narrowFilter.isEmpty())
            return mainFilter;
        if (mainFilter == null) {
            TwinFieldFilter adopted = new TwinFieldFilter();
            adopted.setClauses(new ArrayList<>(narrowFilter.getClauses()));
            return adopted;
        }
        for (TwinFieldClause clause : narrowFilter.getClauses())
            mainFilter.addClause(clause);
        return mainFilter;
    }
}
