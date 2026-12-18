package org.twins.core.unit.service.twin;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.service.twin.TwinService;

import java.sql.BatchUpdateException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit contract of {@link TwinService#failedAliasTwins}: the error of a failed alias insert names the twins
 * the DB error points at (the quoted alias value or twin id, also when it is buried in the cause chain),
 * and every twin of the insert when the error quotes nothing.
 */
class TwinServiceFailedAliasTwinsTest extends BaseUnitTest {

    private static final UUID TWIN_1 = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID TWIN_2 = UUID.fromString("00000000-0000-0000-0000-0000000000e2");
    private static final UUID TWIN_3 = UUID.fromString("00000000-0000-0000-0000-0000000000e3");

    private static TwinAliasEntity alias(UUID twinId, TwinAliasType type, String value) {
        return new TwinAliasEntity().setTwinId(twinId).setAliasTypeId(type).setAlias(value);
    }

    private static Exception duplicateAliasError(String aliasValue) {
        // the shape Spring hands over: the DB message is in the cause chain of the translated exception
        return new DataIntegrityViolationException("JDBC batch", new BatchUpdateException(
                "ERROR: duplicate key value violates unique constraint \"twin_alias_d_c_s\"\n"
                        + "  Detail: Key (domain_id, alias_value)=(00000000-0000-0000-0000-0000000000d1, " + aliasValue
                        + ") already exists.", "23505", new int[]{1}));
    }

    @Test
    void twinsOfTheQuotedAliasValues_areNamed_onlyThem() {
        List<TwinAliasEntity> rows = List.of(
                alias(TWIN_1, TwinAliasType.D, "WNR-D100"),
                alias(TWIN_1, TwinAliasType.C, "TOOL-C50"),
                alias(TWIN_2, TwinAliasType.D, "WNR-D101"),
                alias(TWIN_3, TwinAliasType.C, "TOOL-C51"));

        String report = TwinService.failedAliasTwins(rows, duplicateAliasError("TOOL-C50"));

        assertEquals("(twins: [" + TWIN_1 + "])", report);
    }

    @Test
    void twinQuotedById_isNamed() {
        List<TwinAliasEntity> rows = List.of(
                alias(TWIN_1, TwinAliasType.D, "WNR-D100"),
                alias(TWIN_2, TwinAliasType.D, "WNR-D101"));

        String report = TwinService.failedAliasTwins(rows, new DataIntegrityViolationException(
                "ERROR: insert or update on table \"twin_alias\" violates foreign key constraint\n"
                        + "  Detail: Key (twin_id)=(" + TWIN_2 + ") is not present in table \"twin\"."));

        assertEquals("(twins: [" + TWIN_2 + "])", report);
    }

    @Test
    void nothingQuoted_everyTwinOfTheInsert_isNamed() {
        List<TwinAliasEntity> rows = List.of(
                alias(TWIN_1, TwinAliasType.D, "WNR-D100"),
                alias(TWIN_2, TwinAliasType.C, "TOOL-C50"),
                alias(TWIN_2, TwinAliasType.D, "WNR-D101"),
                alias(TWIN_3, TwinAliasType.M, "#7"));

        String report = TwinService.failedAliasTwins(rows, new RuntimeException("connection reset"));

        assertEquals("(twins: [" + TWIN_1 + ", " + TWIN_2 + ", " + TWIN_3 + "])", report);
    }

    @Test
    void sameValueCarriedByTwoTwins_bothAreNamed() {
        // the DB error quotes a value only: every twin carrying it is named
        List<TwinAliasEntity> rows = List.of(
                alias(TWIN_1, TwinAliasType.D, "WNR-D100"),
                alias(TWIN_2, TwinAliasType.M, "TOOL-C50"),
                alias(TWIN_3, TwinAliasType.C, "TOOL-C50"));

        String report = TwinService.failedAliasTwins(rows, duplicateAliasError("TOOL-C50"));

        assertEquals("(twins: [" + TWIN_2 + ", " + TWIN_3 + "])", report);
    }

    @Test
    void valueIsMatchedWhole_notAsATextFragment() {
        List<TwinAliasEntity> rows = List.of(
                alias(TWIN_1, TwinAliasType.C, "TOOL-C5"),
                alias(TWIN_2, TwinAliasType.C, "TOOL-C50"));

        String report = TwinService.failedAliasTwins(rows, duplicateAliasError("TOOL-C50"));

        assertEquals("(twins: [" + TWIN_2 + "])", report);
    }
}
