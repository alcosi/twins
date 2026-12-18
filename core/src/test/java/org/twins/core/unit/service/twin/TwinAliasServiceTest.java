package org.twins.core.unit.service.twin;

import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.featurer.Featurer;
import org.cambium.featurer.FeaturerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.test.util.ReflectionTestUtils;
import org.twins.core.base.BaseUnitTest;
import org.twins.core.dao.twin.TwinAliasCounterDao;
import org.twins.core.dao.twin.TwinAliasCounterDao.CounterBlock;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinAliasRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.twinoperation.TwinCreate;
import org.twins.core.domain.twinoperation.TwinCreateStage;
import org.twins.core.dto.rest.twin.TwinAliasDTOv1;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.featurer.alias.AliasGenerator;
import org.twins.core.featurer.alias.AliasGenerator.AliasContext;
import org.twins.core.featurer.alias.AliasGenerator.GeneratedAlias;
import org.twins.core.featurer.alias.AliasGeneratorDefault;
import org.twins.core.mappers.rest.mappercontext.MapperContext;
import org.twins.core.mappers.rest.twin.TwinAliasRestDTOMapper;
import org.twins.core.service.auth.AuthService;
import org.twins.core.service.twin.TwinAliasService;
import org.twins.core.service.twin.TwinService;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.eq;

/**
 * Alias creation in two steps: {@code defineMainAliases} reserves the counter numbers in blocks (one call per
 * counter row) and runs the generator, {@code createAliases} inserts the rows and attaches them to the twins.
 */
class TwinAliasServiceTest extends BaseUnitTest {

    private static final UUID DOMAIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID BUSINESS_ACCOUNT_ID = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID TOOL_CLASS_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PROJ_CLASS_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID TASK_CLASS_ID = UUID.fromString("00000000-0000-0000-0000-000000000006");
    private static final UUID SYS_CLASS_ID = UUID.fromString("00000000-0000-0000-0000-000000000007");
    private static final UUID SITE_CLASS_ID = UUID.fromString("00000000-0000-0000-0000-000000000008");
    private static final int CUSTOM_GENERATOR_ID = 7000;

    @Mock
    private TwinAliasRepository twinAliasRepository;
    @Mock
    private TwinAliasCounterDao twinAliasCounterDao;
    @Mock
    private AuthService authService;
    @Mock
    private FeaturerService featurerService;
    @Mock
    private TwinService twinService;

    private TwinAliasService twinAliasService;

    @BeforeEach
    void setUp() {
        twinAliasService = new TwinAliasService(twinAliasRepository, twinAliasCounterDao, authService, featurerService, twinService);
        ReflectionTestUtils.setField(twinAliasService, "self", twinAliasService); // REQUIRES_NEW proxy in production
    }

    private static int seq = 0x100;

    private static TwinClassEntity twinClass(UUID id, String key, OwnerType ownerType) {
        return new TwinClassEntity()
                .setId(id)
                .setKey(key)
                .setDomainId(DOMAIN_ID)
                .setOwnerType(ownerType)
                .setAliasGeneratorFeaturerId(AliasGeneratorDefault.ID_6401);
    }

    private static TwinEntity twin(TwinClassEntity twinClass) {
        return new TwinEntity()
                .setId(UUID.fromString(String.format("00000000-0000-0000-0000-%012x", ++seq)))
                .setTwinClassId(twinClass.getId())
                .setTwinClass(twinClass)
                .setOwnerBusinessAccountId(BUSINESS_ACCOUNT_ID);
    }

    private static TwinCreateStage stage(TwinEntity... twins) throws ServiceException {
        TwinCreateStage stage = new TwinCreateStage(twins.length);
        for (TwinEntity twin : twins) {
            TwinCreate twinCreate = new TwinCreate();
            twinCreate.setTwinEntity(twin);
            stage.add(twinCreate);
        }
        return stage;
    }

    private static Map<TwinAliasType, TwinAliasEntity> byType(List<TwinAliasEntity> rows, UUID twinId) {
        Map<TwinAliasType, TwinAliasEntity> result = new HashMap<>();
        for (TwinAliasEntity row : rows)
            if (row.getTwinId().equals(twinId))
                result.put(row.getAliasTypeId(), row);
        return result;
    }

    private void stubDefaultGenerator() throws Exception {
        AliasGeneratorDefault generator = new AliasGeneratorDefault();
        generator.featurerService = featurerService;
        when(featurerService.getFeaturer(AliasGeneratorDefault.ID_6401, AliasGenerator.class)).thenReturn(generator);
        when(featurerService.extractProperties(any(Featurer.class), nullable(HashMap.class))).thenReturn(new Properties());
    }

    /**
     * One block per counter row: TOOL class x2, PROJ class x1, (BA, PROJ) x1, domain x4.
     */
    private void stubBlocks() {
        when(twinAliasCounterDao.reserveClassNumbers(TOOL_CLASS_ID, 2)).thenReturn(new CounterBlock("tool", 7));
        when(twinAliasCounterDao.reserveClassNumbers(PROJ_CLASS_ID, 1)).thenReturn(new CounterBlock("proj", 4));
        when(twinAliasCounterDao.reserveBusinessAccountNumbers(BUSINESS_ACCOUNT_ID, PROJ_CLASS_ID, 1)).thenReturn(3L);
        when(twinAliasCounterDao.reserveDomainNumbers(DOMAIN_ID, 4)).thenReturn(new CounterBlock("wnr", 10));
    }

    /**
     * Blocks of a stage with one TOOL twin: TOOL class x1, domain x1.
     */
    private void stubSingleToolTwinBlocks() {
        when(twinAliasCounterDao.reserveClassNumbers(TOOL_CLASS_ID, 1)).thenReturn(new CounterBlock("tool", 5));
        when(twinAliasCounterDao.reserveDomainNumbers(DOMAIN_ID, 1)).thenReturn(new CounterBlock("wnr", 7));
    }

    /**
     * A saved twin with its DB-computed alias space in memory, as the creation flow loads it into {@code headTwin}.
     */
    private static TwinEntity savedTwinInSpace(TwinEntity spaceTwin) {
        TwinEntity saved = twin(twinClass(TASK_CLASS_ID, "TASK", OwnerType.DOMAIN_USER));
        saved.setAliasSpaceId(spaceTwin.getId());
        return saved;
    }

    private AliasGenerator customGenerator(java.util.function.Function<AliasContext, GeneratedAlias> onCreate) {
        AliasGenerator generator = new AliasGenerator() {
            @Override
            protected GeneratedAlias onCreate(Properties properties, AliasContext ctx) {
                return onCreate.apply(ctx);
            }

            public GeneratedAlias onClassChange(Properties properties, AliasContext ctx) {
                return null;
            }

            public GeneratedAlias onSpaceChange(Properties properties, AliasContext ctx) {
                return null;
            }
        };
        generator.featurerService = featurerService; // extractProperties needs it
        return generator;
    }

    @Nested
    class DefineMainAliases {

        @Test
        void reservesOneBlockPerCounterAndPicksMainAliasByOwnerType() throws Exception {
            stubDefaultGenerator();
            stubBlocks();
            TwinClassEntity tool = twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN);
            TwinClassEntity proj = twinClass(PROJ_CLASS_ID, "PROJ", OwnerType.DOMAIN_BUSINESS_ACCOUNT);
            TwinClassEntity task = twinClass(TASK_CLASS_ID, "TASK", OwnerType.DOMAIN_USER);
            TwinClassEntity sys = twinClass(SYS_CLASS_ID, "SYS", OwnerType.SYSTEM);
            TwinEntity tool1 = twin(tool), tool2 = twin(tool), proj1 = twin(proj), task1 = twin(task), sys1 = twin(sys);

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(tool1, tool2, proj1, task1, sys1));

            // one UPDATE per counter row, no per-twin counter calls
            verify(twinAliasCounterDao).reserveClassNumbers(TOOL_CLASS_ID, 2);
            verify(twinAliasCounterDao).reserveClassNumbers(PROJ_CLASS_ID, 1);
            verify(twinAliasCounterDao).reserveBusinessAccountNumbers(BUSINESS_ACCOUNT_ID, PROJ_CLASS_ID, 1);
            verify(twinAliasCounterDao).reserveDomainNumbers(DOMAIN_ID, 4);
            verify(twinAliasCounterDao, never()).reserveClassNumbers(eq(SYS_CLASS_ID), anyInt());

            // DOMAIN -> S (no alias space on the twin), C, D
            assertEquals("TOOL-C6", tool1.getMainAlias());
            assertEquals("TOOL-C7", tool2.getMainAlias());
            // DOMAIN_BUSINESS_ACCOUNT -> S (no alias space), B, C
            assertEquals("PROJ-B3", proj1.getMainAlias());
            // DOMAIN_USER -> S (no alias space), D
            assertEquals("WNR-D10", task1.getMainAlias());
            // unsupported owner type: no aliases at all
            assertNull(sys1.getMainAlias());

            // 2 + 2 + 3 + 1 rows, the default generator adds no M rows
            assertEquals(8, rows.size());
            assertTrue(rows.stream().noneMatch(row -> row.getAliasTypeId() == TwinAliasType.M));
            for (TwinAliasEntity row : rows) {
                assertFalse(row.isArchived());
                assertNotNull(row.getId());
                assertNotNull(row.getCreatedAt());
                assertEquals(DOMAIN_ID, row.getDomainId()); // B rows too: the per-domain uniqueness needs it
                assertNotNull(row.getCounter());
            }

            Map<TwinAliasType, TwinAliasEntity> tool1Aliases = byType(rows, tool1.getId());
            assertEquals(2, tool1Aliases.size());
            assertEquals("WNR-D7", tool1Aliases.get(TwinAliasType.D).getAlias());
            assertEquals(7, tool1Aliases.get(TwinAliasType.D).getCounter());
            assertEquals("TOOL-C6", tool1Aliases.get(TwinAliasType.C).getAlias());
            assertEquals(6, tool1Aliases.get(TwinAliasType.C).getCounter());

            Map<TwinAliasType, TwinAliasEntity> proj1Aliases = byType(rows, proj1.getId());
            assertEquals(3, proj1Aliases.size());
            assertEquals("PROJ-B3", proj1Aliases.get(TwinAliasType.B).getAlias());
            assertEquals(BUSINESS_ACCOUNT_ID, proj1Aliases.get(TwinAliasType.B).getBusinessAccountId());
            assertEquals(3, proj1Aliases.get(TwinAliasType.B).getCounter());
            assertEquals("PROJ-C4", proj1Aliases.get(TwinAliasType.C).getAlias());
            assertEquals("WNR-D9", proj1Aliases.get(TwinAliasType.D).getAlias());

            Map<TwinAliasType, TwinAliasEntity> task1Aliases = byType(rows, task1.getId());
            assertEquals(1, task1Aliases.size());
            assertEquals("WNR-D10", task1Aliases.get(TwinAliasType.D).getAlias());
        }

        @Test
        void customGeneratorValue_isStoredAsExtraMainAliasRow() throws Exception {
            TwinEntity tool1 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN).setAliasGeneratorFeaturerId(CUSTOM_GENERATOR_ID));
            stubSingleToolTwinBlocks();
            stubCustomGenerator(ctx -> new GeneratedAlias("#" + ctx.allocated().get(TwinAliasType.D).number(), TwinAliasType.D));

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(tool1));

            assertEquals("#7", tool1.getMainAlias());
            Map<TwinAliasType, TwinAliasEntity> aliases = byType(rows, tool1.getId());
            assertEquals(3, aliases.size());
            assertEquals("#7", aliases.get(TwinAliasType.M).getAlias());
            assertEquals(7, aliases.get(TwinAliasType.M).getCounter()); // the source (D) number
            assertEquals(DOMAIN_ID, aliases.get(TwinAliasType.M).getDomainId());
            assertEquals("WNR-D7", aliases.get(TwinAliasType.D).getAlias());
            assertEquals("TOOL-C5", aliases.get(TwinAliasType.C).getAlias());
        }

        @Test
        void generatorReturningReservedAlias_addsNoExtraRow() throws Exception {
            TwinEntity tool1 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN).setAliasGeneratorFeaturerId(CUSTOM_GENERATOR_ID));
            stubSingleToolTwinBlocks();
            stubCustomGenerator(ctx -> new GeneratedAlias(ctx.allocated().get(TwinAliasType.D).value(), TwinAliasType.D));

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(tool1));

            assertEquals("WNR-D7", tool1.getMainAlias());
            assertEquals(2, rows.size());
            assertTrue(rows.stream().noneMatch(row -> row.getAliasTypeId() == TwinAliasType.M));
        }

        @Test
        void generatorReturningNothing_leavesMainAliasNull() throws Exception {
            TwinEntity tool1 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN).setAliasGeneratorFeaturerId(CUSTOM_GENERATOR_ID));
            stubSingleToolTwinBlocks();
            stubCustomGenerator(ctx -> null);

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(tool1));

            assertNull(tool1.getMainAlias());
            assertEquals(2, rows.size()); // system aliases are still created
        }

        private void stubCustomGenerator(java.util.function.Function<AliasContext, GeneratedAlias> onCreate) throws Exception {
            when(featurerService.getFeaturer(eq(CUSTOM_GENERATOR_ID), eq(AliasGenerator.class))).thenReturn(customGenerator(onCreate));
            when(featurerService.extractProperties(any(Featurer.class), nullable(HashMap.class))).thenReturn(new Properties());
        }

        @Test
        void onlyUnsupportedOwnerTypes_reservesNothing() throws Exception {
            TwinEntity sys1 = twin(twinClass(SYS_CLASS_ID, "SYS", OwnerType.SYSTEM));

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(sys1));

            assertTrue(rows.isEmpty());
            assertNull(sys1.getMainAlias());
            verifyNoInteractions(twinAliasCounterDao);
            verifyNoInteractions(featurerService);
        }

        @Test
        void defaultGeneratorPreference_followsOwnerType() {
            assertEquals(List.of(TwinAliasType.S, TwinAliasType.C, TwinAliasType.D), AliasGeneratorDefault.preference(OwnerType.DOMAIN));
            assertEquals(List.of(TwinAliasType.S, TwinAliasType.B, TwinAliasType.C), AliasGeneratorDefault.preference(OwnerType.DOMAIN_BUSINESS_ACCOUNT));
            assertEquals(List.of(TwinAliasType.S, TwinAliasType.D), AliasGeneratorDefault.preference(OwnerType.DOMAIN_USER));
            assertTrue(AliasGeneratorDefault.preference(OwnerType.SYSTEM).isEmpty());
        }

        @Test
        void spaceAlias_oneRegisterPerSpace_regardlessOfOwnerType() throws Exception {
            stubDefaultGenerator();
            // saved space twins (the S register is looked up by the alias space id) and saved heads inside them
            TwinEntity spaceTwin = twin(twinClass(SITE_CLASS_ID, "SITE", OwnerType.DOMAIN_USER).setAliasSpace(true));
            spaceTwin.setAliasSpaceId(spaceTwin.getId());
            TwinEntity missingSpaceTwin = twin(twinClass(SITE_CLASS_ID, "SITE", OwnerType.DOMAIN_USER).setAliasSpace(true));
            missingSpaceTwin.setAliasSpaceId(missingSpaceTwin.getId()); // no register row: a dangling alias space
            TwinEntity head1 = savedTwinInSpace(spaceTwin);
            TwinEntity head2 = savedTwinInSpace(spaceTwin);
            TwinEntity danglingHead = savedTwinInSpace(missingSpaceTwin);
            when(twinAliasCounterDao.reserveSpaceNumbers(spaceTwin.getId(), 2)).thenReturn(new CounterBlock("tws", 9));
            when(twinAliasCounterDao.reserveSpaceNumbers(missingSpaceTwin.getId(), 1)).thenReturn(null);
            when(twinAliasCounterDao.reserveClassNumbers(TOOL_CLASS_ID, 2)).thenReturn(new CounterBlock("tool", 5));
            when(twinAliasCounterDao.reserveClassNumbers(PROJ_CLASS_ID, 1)).thenReturn(new CounterBlock("proj", 6));
            when(twinAliasCounterDao.reserveBusinessAccountNumbers(BUSINESS_ACCOUNT_ID, PROJ_CLASS_ID, 1)).thenReturn(3L);
            when(twinAliasCounterDao.reserveDomainNumbers(DOMAIN_ID, 4)).thenReturn(new CounterBlock("wnr", 10));
            TwinEntity inside1 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN)).setHeadTwinId(head1.getId()).setHeadTwin(head1);
            TwinEntity inside2 = twin(twinClass(PROJ_CLASS_ID, "PROJ", OwnerType.DOMAIN_BUSINESS_ACCOUNT)).setHeadTwinId(head2.getId()).setHeadTwin(head2);
            TwinEntity dangling = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN)).setHeadTwinId(danglingHead.getId()).setHeadTwin(danglingHead);
            TwinEntity spaceTwinItself = twin(twinClass(SITE_CLASS_ID, "SITE", OwnerType.DOMAIN_USER).setAliasSpace(true)); // a space twin: not inside its own space

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(inside1, inside2, dangling, spaceTwinItself));

            // the space of every twin is the alias space of its head; one load call for the stage
            verify(twinService).loadHead(argThat((Collection<TwinEntity> loaded) -> loaded.size() == 4));
            assertEquals(spaceTwin.getId(), inside1.getAliasSpaceId());
            assertEquals(spaceTwin.getId(), inside2.getAliasSpaceId());
            assertEquals(missingSpaceTwin.getId(), dangling.getAliasSpaceId());
            // one block per space, the owner type of the class does not matter
            verify(twinAliasCounterDao).reserveSpaceNumbers(spaceTwin.getId(), 2);
            verify(twinAliasCounterDao).reserveSpaceNumbers(missingSpaceTwin.getId(), 1);
            // S wins over C/B/D of any owner type
            assertEquals("TWS-S8", inside1.getMainAlias());
            assertEquals("TWS-S9", inside2.getMainAlias());
            // dangling space row: S is skipped, the rest of the aliases is still created
            assertEquals("TOOL-C5", dangling.getMainAlias());
            assertNull(byType(rows, dangling.getId()).get(TwinAliasType.S));
            // the space twin itself is not inside its own space
            assertEquals(spaceTwinItself.getId(), spaceTwinItself.getAliasSpaceId());
            assertEquals("WNR-D10", spaceTwinItself.getMainAlias());
            assertNull(byType(rows, spaceTwinItself.getId()).get(TwinAliasType.S));

            Map<TwinAliasType, TwinAliasEntity> inside1Aliases = byType(rows, inside1.getId());
            assertEquals("TWS-S8", inside1Aliases.get(TwinAliasType.S).getAlias());
            assertEquals(8, inside1Aliases.get(TwinAliasType.S).getCounter());
            assertNull(inside1Aliases.get(TwinAliasType.S).getBusinessAccountId()); // domain scope, like D/C
            assertEquals(DOMAIN_ID, inside1Aliases.get(TwinAliasType.S).getDomainId());
            assertEquals("TWS-S9", byType(rows, inside2.getId()).get(TwinAliasType.S).getAlias());
        }

        @Test
        void spaceAlias_spaceOfTheHead_isReadFromTheSavedHead() throws Exception {
            stubDefaultGenerator();
            // saved twins: a space twin with its register row, a head inside it, a head outside any space
            TwinEntity savedSpaceTwin = twin(twinClass(SITE_CLASS_ID, "SITE", OwnerType.DOMAIN_USER).setAliasSpace(true));
            savedSpaceTwin.setAliasSpaceId(savedSpaceTwin.getId());
            TwinEntity savedHead = savedTwinInSpace(savedSpaceTwin);
            TwinEntity savedRoot = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN)); // no alias space
            TwinClassEntity siteClass = twinClass(SITE_CLASS_ID, "SITE", OwnerType.DOMAIN_USER).setAliasSpace(true);
            TwinEntity childOfSavedHead = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN)).setHeadTwinId(savedHead.getId()).setHeadTwin(savedHead); // head already loaded by the creation flow
            TwinEntity childOfSavedRoot = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN)).setHeadTwinId(savedRoot.getId()); // head not loaded yet
            TwinEntity orphan = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN));
            TwinEntity newSpaceTwin = twin(siteClass);
            doAnswer(invocation -> {
                childOfSavedRoot.setHeadTwin(savedRoot);
                return null;
            }).when(twinService).loadHead(anyCollection());
            when(twinAliasCounterDao.reserveSpaceNumbers(savedSpaceTwin.getId(), 1)).thenReturn(new CounterBlock("tws", 4));
            when(twinAliasCounterDao.reserveClassNumbers(TOOL_CLASS_ID, 3)).thenReturn(new CounterBlock("tool", 6));
            when(twinAliasCounterDao.reserveDomainNumbers(DOMAIN_ID, 4)).thenReturn(new CounterBlock("wnr", 10));

            List<TwinAliasEntity> rows = twinAliasService.defineMainAliases(stage(childOfSavedHead, childOfSavedRoot, orphan, newSpaceTwin));

            // one load call for the stage: the loaded head and the twin without a head are skipped inside it
            verify(twinService).loadHead(argThat((Collection<TwinEntity> loaded) -> loaded.size() == 4));
            assertEquals(savedSpaceTwin.getId(), childOfSavedHead.getAliasSpaceId());
            assertNull(childOfSavedRoot.getAliasSpaceId());
            assertNull(orphan.getAliasSpaceId());
            assertEquals(newSpaceTwin.getId(), newSpaceTwin.getAliasSpaceId());
            // S is reserved against the saved space register only
            verify(twinAliasCounterDao).reserveSpaceNumbers(savedSpaceTwin.getId(), 1);
            verify(twinAliasCounterDao, never()).reserveSpaceNumbers(eq(newSpaceTwin.getId()), anyInt());
            assertEquals("TWS-S4", childOfSavedHead.getMainAlias());
            assertEquals("TOOL-C5", childOfSavedRoot.getMainAlias());
            assertEquals("TOOL-C6", orphan.getMainAlias());
            assertEquals("WNR-D10", newSpaceTwin.getMainAlias()); // a space twin gets no S of its own space
            assertEquals(3 + 2 + 2 + 1, rows.size()); // S, C, D / C, D / C, D / D - no M rows of the default generator
        }
    }

    @Nested
    class CreateAliases {

        @Test
        void insertsRowsAndAttachesThemToTwins() {
            TwinEntity twin1 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN));
            TwinEntity twin2 = twin(twinClass(TOOL_CLASS_ID, "TOOL", OwnerType.DOMAIN));
            TwinAliasEntity row1 = new TwinAliasEntity().setId(UUID.randomUUID()).setTwinId(twin1.getId()).setAliasTypeId(TwinAliasType.D);
            TwinAliasEntity row2 = new TwinAliasEntity().setId(UUID.randomUUID()).setTwinId(twin1.getId()).setAliasTypeId(TwinAliasType.C);
            TwinAliasEntity archived = new TwinAliasEntity().setId(UUID.randomUUID()).setTwinId(twin1.getId()).setAliasTypeId(TwinAliasType.C).setArchived(true);

            List<TwinAliasEntity> inserted = twinAliasService.createAliases(List.of(row1, row2, archived), List.of(twin1, twin2));

            verify(twinAliasCounterDao).insertAliases(inserted);
            assertEquals(List.of(row1, row2, archived), inserted);
            assertEquals(3, twin1.getTwinAliases().size()); // keyed by alias id: several rows of one type fit
            assertTrue(twin2.getTwinAliases().isEmpty());
            assertEquals(row1, twinAliasService.getAlias(twin1, TwinAliasType.D));
            assertEquals(row2, twinAliasService.getAlias(twin1, TwinAliasType.C)); // non-archived wins
            assertNull(twinAliasService.getAlias(twin2, TwinAliasType.D));
            assertEquals(List.of(row1, row2), twinAliasService.getActiveAliases(twin1));
        }

        @Test
        void noRows_insertsNothing() {
            TwinEntity twin1 = twin(twinClass(SYS_CLASS_ID, "SYS", OwnerType.SYSTEM));

            List<TwinAliasEntity> inserted = twinAliasService.createAliases(List.of(), List.of(twin1));

            assertTrue(inserted.isEmpty());
            verify(twinAliasCounterDao, never()).insertAliases(any());
            assertNotNull(twin1.getTwinAliases());
            assertTrue(twin1.getTwinAliases().isEmpty());
        }
    }

    @Nested
    class AliasDto {

        private final TwinAliasRestDTOMapper mapper = new TwinAliasRestDTOMapper();

        private Kit<TwinAliasEntity, UUID> loadedAliases() {
            Kit<TwinAliasEntity, UUID> aliases = new Kit<>(TwinAliasEntity::getId);
            aliases.add(new TwinAliasEntity().setId(UUID.randomUUID()).setAliasTypeId(TwinAliasType.D).setAlias("WNR-D7"));
            aliases.add(new TwinAliasEntity().setId(UUID.randomUUID()).setAliasTypeId(TwinAliasType.C).setAlias("TOOL-C6").setArchived(true));
            return aliases;
        }

        @Test
        void convertsAllRows_noFiltering() throws Exception {
            MapperContext mapperContext = MapperContext.create();

            List<TwinAliasDTOv1> result = mapper.convertCollection(loadedAliases(), mapperContext);

            // archived rows included: the archived filter lives in TwinBaseRestDTOMapper
            assertEquals(2, result.size());
            assertEquals(TwinAliasType.D, result.getFirst().type());
            assertEquals("WNR-D7", result.getFirst().key());
            assertFalse(result.getFirst().archived());
            assertEquals("TOOL-C6", result.get(1).key());
            assertTrue(result.get(1).archived());
        }

        @Test
        void nullKit_returnsNull() throws Exception {
            assertNull(mapper.convertCollection((Kit<TwinAliasEntity, ?>) null, MapperContext.create()));
        }
    }
}
