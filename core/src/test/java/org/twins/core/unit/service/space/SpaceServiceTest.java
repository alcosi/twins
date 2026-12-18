package org.twins.core.unit.service.space;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.space.SpaceEntity;
import org.twins.core.dao.space.SpaceRepository;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.featurer.alias.AliasGeneratorDefault;
import org.twins.core.service.permission.PermissionSchemaService;
import org.twins.core.service.space.SpaceService;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Space register rows are created together with the space twins; the key of a space is the prefix of the S aliases
 * of the twins inside it.
 */
class SpaceServiceTest extends BaseUnitTest {

    private static final UUID DOMAIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Mock
    private SpaceRepository spaceRepository;

    // SpaceService also hosts loadPermissionSchema (the @Transient permissionSchema leg of SpaceEntity): unused here
    @Mock
    private PermissionSchemaService permissionSchemaService;

    private SpaceService spaceService;

    @BeforeEach
    void setUp() {
        spaceService = new SpaceService(spaceRepository, permissionSchemaService);
    }

    private static TwinClassEntity twinClass(UUID id, String key, boolean aliasSpace) {
        return new TwinClassEntity()
                .setId(id)
                .setKey(key)
                .setDomainId(DOMAIN_ID)
                .setOwnerType(OwnerType.DOMAIN)
                .setAliasSpace(aliasSpace)
                .setAliasGeneratorFeaturerId(AliasGeneratorDefault.ID_6401);
    }

    private static TwinEntity twin(UUID id, TwinClassEntity twinClass, String mainAlias) {
        return new TwinEntity()
                .setId(id)
                .setTwinClassId(twinClass.getId())
                .setTwinClass(twinClass)
                .setMainAlias(mainAlias);
    }

    private static TwinAliasEntity alias(UUID twinId, TwinAliasType type, String value) {
        return new TwinAliasEntity().setTwinId(twinId).setAliasTypeId(type).setAlias(value);
    }

    @Nested
    class CreateSpaces {

        @Test
        void collectsOneRowPerSpaceTwin_withTheKeyOfTheSpace() {
            UUID spaceTwinId = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
            UUID plainTwinId = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
            TwinEntity spaceTwin = twin(spaceTwinId, twinClass(UUID.randomUUID(), "SITE", true), "SITE-C12");
            TwinEntity plainTwin = twin(plainTwinId, twinClass(UUID.randomUUID(), "TOOL", false), "TOOL-C5");
            List<TwinAliasEntity> aliasRows = List.of(
                    alias(spaceTwinId, TwinAliasType.C, "SITE-C12"),
                    alias(spaceTwinId, TwinAliasType.D, "WNR-D7"),
                    alias(plainTwinId, TwinAliasType.C, "TOOL-C5"));
            TwinChangesCollector collector = new TwinChangesCollector();

            spaceService.createSpaces(List.of(spaceTwin, plainTwin), aliasRows, collector);

            Set<SpaceEntity> spaces = collector.getSaveEntities(SpaceEntity.class);
            assertEquals(1, spaces.size()); // only the space twin gets a register row
            SpaceEntity row = spaces.iterator().next();
            assertEquals(spaceTwinId, row.getTwinId());
            assertEquals(spaceTwinId, row.getId()); // the id of a space is the id of its twin
            assertEquals("SITE-C12", row.getKey());
            assertNull(row.getAliasCounter()); // insertable = false: the column takes its DB default (0)
            assertEquals(1, collector.getSaveEntityMap().size()); // nothing but SpaceEntity was collected
        }

        @Test
        void noSpaceTwins_collectsNothing() {
            TwinEntity plainTwin = twin(UUID.randomUUID(), twinClass(UUID.randomUUID(), "TOOL", false), "TOOL-C5");
            TwinChangesCollector collector = new TwinChangesCollector();

            spaceService.createSpaces(List.of(plainTwin), List.of(alias(plainTwin.getId(), TwinAliasType.D, "WNR-D7")), collector);

            assertTrue(collector.getSaveEntities(SpaceEntity.class).isEmpty());
            assertFalse(collector.hasChanges());
        }
    }

    @Nested
    class SpaceKey {

        private final UUID spaceTwinId = UUID.fromString("3f2a9c1b-2d3e-0000-0000-0000000000b1");
        private final TwinClassEntity spaceClass = twinClass(UUID.randomUUID(), "SITE", true);

        @Test
        void mainAlias_isTheKey_whenItIsTheDomainUniqueClassAlias() {
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, "SITE-C12");

            assertEquals("SITE-C12", SpaceService.spaceKey(spaceTwin, List.of(
                    alias(spaceTwinId, TwinAliasType.C, "SITE-C12"),
                    alias(spaceTwinId, TwinAliasType.D, "WNR-D7"))));
        }

        @Test
        void mainAlias_isTheKey_whenItIsTheDomainAlias() {
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, "WNR-D100");

            assertEquals("WNR-D100", SpaceService.spaceKey(spaceTwin, List.of(
                    alias(spaceTwinId, TwinAliasType.D, "WNR-D100"))));
        }

        @Test
        void businessAccountMainAlias_fallsBackToTheDomainAlias() {
            // a B alias is unique only inside its business account, an S alias must be unique in the domain
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, "PROJ-B3");

            assertEquals("WNR-D9", SpaceService.spaceKey(spaceTwin, List.of(
                    alias(spaceTwinId, TwinAliasType.B, "PROJ-B3"),
                    alias(spaceTwinId, TwinAliasType.C, "PROJ-C4"),
                    alias(spaceTwinId, TwinAliasType.D, "WNR-D9"))));
        }

        @Test
        void customGeneratorMainAlias_fallsBackToTheDomainAlias() {
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, "#7");

            assertEquals("WNR-D7", SpaceService.spaceKey(spaceTwin, List.of(
                    alias(spaceTwinId, TwinAliasType.D, "WNR-D7"),
                    alias(spaceTwinId, TwinAliasType.C, "TOOL-C5"))));
        }

        @Test
        void noAliases_keyIsTheFullIdInHex() {
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, null);

            assertEquals("3F2A9C1B2D3E000000000000000000B1", SpaceService.spaceKey(spaceTwin, List.of()));
        }

        @Test
        void idsWithTheSamePrefix_getDifferentKeys() {
            // seeded id ranges differ in one segment only: a slice of the id is not a unique key
            UUID firstId = UUID.fromString("211f6075-f175-41cd-a804-934201ec9617");
            UUID secondId = UUID.fromString("211f6075-f175-41cd-a804-934201ec9618");

            assertNotEquals(SpaceService.spaceKey(twin(firstId, spaceClass, null), List.of()),
                    SpaceService.spaceKey(twin(secondId, spaceClass, null), List.of()));
        }

        @Test
        void aliasRowsOfOtherTwins_areIgnored() {
            TwinEntity spaceTwin = twin(spaceTwinId, spaceClass, null);
            UUID otherTwinId = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

            assertEquals("3F2A9C1B2D3E000000000000000000B1", SpaceService.spaceKey(spaceTwin, List.of(
                    alias(otherTwinId, TwinAliasType.D, "WNR-D7"),
                    alias(otherTwinId, TwinAliasType.C, "SITE-C1"))));
        }
    }
}
