package org.twins.core.dao.twin;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.twins.core.dao.AdvancedEntityManager;

import java.util.List;
import java.util.UUID;

/**
 * Counter block reservations and the bulk insert for twin aliases. Plain JDBC on purpose:
 * a block is reserved with a single {@code UPDATE ... RETURNING} per counter row (one lock per block instead of
 * one per twin) and the alias rows are inserted with one JDBC batch.
 * Participates in the Spring-managed transaction of the caller (the connection bound by JpaTransactionManager).
 */
@Repository
@RequiredArgsConstructor
public class TwinAliasCounterDao {
    private final JdbcTemplate jdbcTemplate;
    private final AdvancedEntityManager advancedEntityManager;

    /**
     * Reserved block of a counter: {@code key} of the counter owner (domain / twin class / space) and the last
     * allocated number, the block covers {@code lastNumber - size + 1 .. lastNumber}.
     */
    public record CounterBlock(String key, long lastNumber) {
    }

    /**
     * Reserves {@code count} D-numbers of the domain. The counter lives in {@code domain_alias_register},
     * so attachment deletes that update the {@code domain} row do not block alias reservation.
     */
    public CounterBlock reserveDomainNumbers(UUID domainId, int count) {
        return jdbcTemplate.queryForObject(
                "update domain_alias_register " +
                        "set alias_counter = coalesce(alias_counter, 0) + ? " +
                        "where domain_id = ? " +
                        "returning (select key from domain where id = domain_alias_register.domain_id) as key, alias_counter",
                (rs, rowNum) -> new CounterBlock(rs.getString("key"), rs.getLong("alias_counter")),
                count, domainId);
    }

    /**
     * Reserves {@code count} C-numbers of the twin class. The counter lives in {@code twin_class_alias_register},
     * so twin insert/delete triggers that update {@code twin_class_counter_register} do not block alias reservation.
     */
    public CounterBlock reserveClassNumbers(UUID twinClassId, int count) {
        return jdbcTemplate.queryForObject(
                "update twin_class_alias_register " +
                        "set alias_counter = coalesce(alias_counter, 0) + ? " +
                        "where twin_class_id = ? " +
                        "returning (select key from twin_class where id = twin_class_alias_register.twin_class_id) as key, alias_counter",
                (rs, rowNum) -> new CounterBlock(rs.getString("key"), rs.getLong("alias_counter")),
                count, twinClassId);
    }

    /**
     * Reserves {@code count} S-numbers of the space identified by its twin id (the space row is locked until the
     * transaction ends). The space register is one per space ({@code space.alias_counter}): every twin inside the
     * space takes the next number, regardless of its class owner type.
     *
     * @return null when there is no space row for the twin id (dangling {@code twin.alias_space_id}): the caller
     * skips the S aliases instead of failing the creation
     */
    public CounterBlock reserveSpaceNumbers(UUID spaceTwinId, int count) {
        // query (not queryForObject): an UPDATE ... RETURNING with no matching row returns an empty result,
        // and queryForObject would throw EmptyResultDataAccessException instead of the promised null
        List<CounterBlock> blocks = jdbcTemplate.query(
                "update space set alias_counter = coalesce(alias_counter, 0) + ? " +
                        "where twin_id = ? returning key, alias_counter",
                (rs, rowNum) -> new CounterBlock(rs.getString("key"), rs.getLong("alias_counter")),
                count, spaceTwinId);
        return blocks.isEmpty() ? null : blocks.getFirst();
    }

    /**
     * Reserves {@code count} B-numbers for the pair (business account, twin class). The counter row is created with
     * {@code count} on the first use and locked until the transaction ends.
     *
     * @return last allocated number
     */
    public long reserveBusinessAccountNumbers(UUID businessAccountId, UUID twinClassId, int count) {
        Long lastNumber = jdbcTemplate.queryForObject(
                "insert into twin_business_account_alias_counter (id, business_account_id, twin_class_id, alias_counter) " +
                        "values (gen_random_uuid(), ?, ?, ?) " +
                        "on conflict on constraint twin_business_account_alias_counter_uniq " +
                        "do update set alias_counter = twin_business_account_alias_counter.alias_counter + excluded.alias_counter " +
                        "returning alias_counter",
                Long.class, businessAccountId, twinClassId, count);
        if (lastNumber == null)
            throw new IllegalStateException("No business account alias counter returned for business account "
                    + businessAccountId + ", twin class " + twinClassId);
        return lastNumber;
    }

    /**
     * Inserts all alias rows in one JDBC batch. {@code twin_alias.twin_id} is an FK: the twins must already be saved.
     */
    public void insertAliases(List<TwinAliasEntity> aliases) {
        advancedEntityManager.insertOnConflictDoNothing(aliases, List.of(TwinAliasEntity.Fields.id));
    }
}
