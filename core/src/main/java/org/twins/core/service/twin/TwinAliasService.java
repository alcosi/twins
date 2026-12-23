package org.twins.core.service.twin;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.common.util.StringUtils;
import org.cambium.common.util.UuidUtils;
import org.cambium.featurer.FeaturerService;
import org.cambium.service.EntitySmartService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.twins.core.dao.twin.TwinAliasCounterDao;
import org.twins.core.dao.twin.TwinAliasCounterDao.CounterBlock;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinAliasRepository;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.dao.twinclass.TwinClassEntity;
import org.twins.core.domain.ApiUser;
import org.twins.core.domain.twinoperation.TwinCreateStage;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.enums.twinclass.OwnerType;
import org.twins.core.exception.ErrorCodeTwins;
import org.twins.core.featurer.alias.AliasGenerator;
import org.twins.core.featurer.alias.AliasGenerator.AliasContext;
import org.twins.core.featurer.alias.AliasGenerator.GeneratedAlias;
import org.twins.core.featurer.alias.AliasGenerator.ReservedAlias;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.auth.AuthService;

import java.sql.Timestamp;
import java.util.*;
import java.util.function.Function;

import static org.twins.core.enums.twin.TwinAliasType.*;

@Lazy
@Slf4j
@Service
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class TwinAliasService extends TwinsEntitySecureFindService<TwinAliasEntity> {
    private final TwinAliasRepository twinAliasRepository;
    private final TwinAliasCounterDao twinAliasCounterDao;
    private final AuthService authService;
    @Lazy
    private final FeaturerService featurerService;
    @Lazy
    private final TwinService twinService;
    /**
     * Proxy of this service: class and domain counter blocks have to be reserved in their own short transactions
     * ({@link #reserveClassNumbers}, {@link #reserveDomainNumbers}), which only works through the Spring proxy.
     */
    @Autowired
    private TwinAliasService self;

    @Override
    public CrudRepository<TwinAliasEntity, UUID> entityRepository() {
        return twinAliasRepository;
    }

    @Override
    public Function<TwinAliasEntity, UUID> entityGetIdFunction() {
        return TwinAliasEntity::getId;
    }

    @Override
    public boolean isEntityReadDenied(TwinAliasEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        return false;
    }

    @Override
    public boolean validateEntity(TwinAliasEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    public TwinEntity findTwinByAlias(String twinAlias) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        var twin = twinAliasRepository.findTwinByAlias(
                twinAlias, apiUser.getDomainId(), apiUser.getBusinessAccountId(), apiUser.getUserId());
        if (twin == null)
            throw new ServiceException(ErrorCodeTwins.TWIN_ALIAS_UNKNOWN, "unknown twin alias[" + twinAlias + "]");
        return twin;
    }

    /**
     * Loads all alias rows of the twin (archived included, the DTO mapper filters them by
     * {@code TwinAliasCollectionFilterArchivedMode}) into {@link TwinEntity#getTwinAliases()} keyed by alias id.
     */
    public void loadAliases(TwinEntity twinEntity) {
        loadAliases(Collections.singletonList(twinEntity));
    }

    public void loadAliases(Collection<TwinEntity> twinEntities) {
        loadKit(twinEntities,
                TwinEntity::getId,
                TwinEntity::getTwinAliases,
                TwinEntity::setTwinAliases,
                twinAliasRepository::findAllByTwinIdIn,
                TwinAliasEntity::getId,
                TwinAliasEntity::getTwinId,
                TwinAliasEntity::setTwin);
    }

    /**
     * Returns the only non-archived alias of the twin with the given type, or null.
     */
    public TwinAliasEntity getAlias(TwinEntity twin, TwinAliasType aliasType) {
        Kit<TwinAliasEntity, UUID> aliases = twin.getTwinAliases();
        if (aliases == null || aliases.isEmpty())
            return null;
        for (TwinAliasEntity alias : aliases.getList())
            if (!alias.isArchived() && alias.getAliasTypeId() == aliasType)
                return alias;
        return null;
    }

    /**
     * Returns all non-archived aliases of the twin.
     */
    public List<TwinAliasEntity> getActiveAliases(TwinEntity twin) {
        Kit<TwinAliasEntity, UUID> aliases = twin.getTwinAliases();
        if (aliases == null || aliases.isEmpty())
            return List.of();
        return aliases.getList().stream().filter(alias -> !alias.isArchived()).toList();
    }

    /**
     * Step 1 of alias creation. Called when the twins of the stage are fully prepared ({@code TwinService.createTwins(stage, collector)})
     * and before they are saved:
     * <ol>
     *   <li>the alias space of every twin is resolved in memory ({@link #resolveAliasSpaces}): the twin itself when
     *       its class is an alias space, otherwise the space of its loaded head — the generator needs it before the DB
     *       materializes {@code twin.alias_space_id} on insert;</li>
     *   <li>C (twin class) numbers are reserved in blocks in a short separate transaction ({@link #reserveClassNumbers}),
     *       so the {@code twin_class_alias_register} row is not locked for the whole stage;</li>
     *   <li>B (business account + twin class) counters are reserved in blocks inside the creation transaction;</li>
     *   <li>S (space) numbers are reserved in blocks from {@code space.alias_counter} for the twins with a non-null
     *       {@code alias_space_id}: one register per space, the class owner type does not matter. The space twin
     *       itself is not inside its own space and gets no S alias;</li>
     *   <li>D (domain) counter is reserved in blocks in a short separate transaction ({@link #reserveDomainNumbers}),
     *       so the hot {@code domain_alias_register} row is not locked for the whole stage;</li>
     *   <li>the alias generator of each twin class is run once with all reserved numbers and its result is set as
     *       {@code twin.mainAlias}, so the twin INSERT already carries it.</li>
     * </ol>
     * Short reservations run class counters first, then domain counters. Inside the creation transaction the
     * remaining lock order is business account counter -> space counter.
     *
     * @return alias rows to insert with {@link #createAliases(List, Collection)} after the twins are saved
     * (twin_alias.twin_id is an FK), never null
     */
    public List<TwinAliasEntity> defineMainAliases(TwinCreateStage stage) throws ServiceException {
        List<TwinEntity> twins = new ArrayList<>();
        Map<UUID, List<TwinEntity>> twinsByClass = new LinkedHashMap<>();
        Map<BusinessAccountClass, List<TwinEntity>> twinsByBusinessAccountClass = new LinkedHashMap<>();
        Map<UUID, List<TwinEntity>> twinsBySpace = new LinkedHashMap<>();
        Map<UUID, List<TwinEntity>> twinsByDomain = new LinkedHashMap<>();
        Map<UUID, Map<TwinAliasType, ReservedAlias>> allocatedByTwin = new HashMap<>();
        for (TwinEntity twin : stage.getEntities()) {
            TwinClassEntity twinClass = twin.getTwinClass();
            OwnerType ownerType = twinClass.getOwnerType();
            if (!isSystemAliasSupported(ownerType)) {
                log.warn("Unsupported owner type for alias creation: {} (twin class {})", ownerType, twinClass.getId());
                continue;
            }
            twins.add(twin);
            allocatedByTwin.put(twin.getId(), new EnumMap<>(TwinAliasType.class));
            if (ownerType == OwnerType.DOMAIN || ownerType == OwnerType.DOMAIN_BUSINESS_ACCOUNT)
                twinsByClass.computeIfAbsent(twin.getTwinClassId(), k -> new ArrayList<>()).add(twin);
            if (ownerType == OwnerType.DOMAIN_BUSINESS_ACCOUNT && twin.getOwnerBusinessAccountId() != null)
                twinsByBusinessAccountClass.computeIfAbsent(new BusinessAccountClass(twin.getOwnerBusinessAccountId(), twin.getTwinClassId()), k -> new ArrayList<>()).add(twin);
            twinsByDomain.computeIfAbsent(twinClass.getDomainId(), k -> new ArrayList<>()).add(twin);
        }
        List<TwinAliasEntity> rows = new ArrayList<>(twins.size() * 4);
        if (twins.isEmpty())
            return rows;

        // one S register per space, whatever the class owner type is; a space twin pointing at itself is skipped
        resolveAliasSpaces(twins);
        for (TwinEntity twin : twins)
            if (twin.getAliasSpaceId() != null && !twin.getAliasSpaceId().equals(twin.getId()))
                twinsBySpace.computeIfAbsent(twin.getAliasSpaceId(), k -> new ArrayList<>()).add(twin);

        // 1. class counters (C), short separate transaction
        self.reserveClassNumbers(twinsByClass, allocatedByTwin, rows);
        // 2. business account counters (B), creation transaction. B counter is per (business account, class),
        //   the key of a B alias is the class key.
        for (Map.Entry<BusinessAccountClass, List<TwinEntity>> entry : twinsByBusinessAccountClass.entrySet()) {
            List<TwinEntity> counterTwins = entry.getValue();
            BusinessAccountClass counter = entry.getKey();
            long lastNumber = twinAliasCounterDao.reserveBusinessAccountNumbers(counter.businessAccountId(), counter.twinClassId(), counterTwins.size());
            String classKey = counterTwins.getFirst().getTwinClass().getKey();
            assignNumbers(counterTwins, B, new CounterBlock(classKey, lastNumber), allocatedByTwin, rows);
        }
        // 3. space counters (S), creation transaction. A space twin gets its register row right after its INSERT
        //    (SpaceService.createSpaces) and its children are always created by a later stage (the head is a stage
        //    dependency), so a missing row can only be a dangling alias_space_id: the S aliases are skipped,
        //    the rest of the aliases is still created
        for (Map.Entry<UUID, List<TwinEntity>> entry : twinsBySpace.entrySet()) {
            CounterBlock block = twinAliasCounterDao.reserveSpaceNumbers(entry.getKey(), entry.getValue().size());
            if (block == null) {
                log.warn("No space row for alias space[{}], S aliases are skipped for [{}] twins", entry.getKey(), entry.getValue().size());
                continue;
            }
            assignNumbers(entry.getValue(), S, block, allocatedByTwin, rows);
        }
        // 4. domain counters (D), short separate transaction
        self.reserveDomainNumbers(twinsByDomain, allocatedByTwin, rows);

        // 5. generators
        Map<Integer, AliasGenerator> generators = new HashMap<>();
        for (TwinEntity twin : twins) {
            TwinClassEntity twinClass = twin.getTwinClass();
            Map<TwinAliasType, ReservedAlias> allocated = allocatedByTwin.get(twin.getId());
            AliasGenerator generator = generators.get(twinClass.getAliasGeneratorFeaturerId());
            if (generator == null) {
                generator = featurerService.getFeaturer(twinClass.getAliasGeneratorFeaturerId(), AliasGenerator.class);
                generators.put(twinClass.getAliasGeneratorFeaturerId(), generator);
            }
            GeneratedAlias main = generator.onCreate(twinClass.getAliasGeneratorParams(), new AliasContext(twin, twinClass, allocated));
            if (main == null || StringUtils.isBlank(main.value()))
                continue;
            twin.setMainAlias(main.value());
            boolean isSystemAlias = allocated.values().stream().anyMatch(reserved -> reserved.value().equals(main.value()));
            if (!isSystemAlias) {
                // a custom value must be searchable by alias too: stored as an extra M row
                ReservedAlias source = main.counterType() == null ? null : allocated.get(main.counterType());
                rows.add(newAliasRow(twin, M, main.value(), source == null ? null : source.number()));
            }
        }
        return rows;
    }

    /**
     * Alias space of the stage twins before their INSERT: the DB computes {@code twin.alias_space_id} on insert only
     * ({@code hierarchydetecttree}), while the S reservation and the alias generators run before it. Same rule as the
     * DB: a twin of a class with {@code alias_space = true} is a space itself, any other twin is inside the space of
     * its head. The head of a stage twin is never a twin of the same stage (it is a stage dependency, see
     * {@code TwinService.splitOnStages}), it is a saved twin with the value already in memory, and the creation flow
     * has loaded it into {@link TwinEntity#getHeadTwin()} ({@code TwinService.setHeadSafe}), so normally there is no
     * query here.
     */
    private void resolveAliasSpaces(List<TwinEntity> twins) throws ServiceException {
        twinService.loadHead(twins);
        for (TwinEntity twin : twins) {
            if (Boolean.TRUE.equals(twin.getTwinClass().getAliasSpace()))
                twin.setAliasSpaceId(twin.getId()); // the twin is a space itself
            else if (twin.getHeadTwin() != null)
                twin.setAliasSpaceId(twin.getHeadTwin().getAliasSpaceId()); // inside the space of the head
        }
    }

    /**
     * Reserves C-numbers of every twin class of the stage. Runs in its own short transaction on purpose: the
     * counter lives in {@code twin_class_alias_register}, while twin insert/delete triggers update
     * {@code twin_class_counter_register}. The alias lock is held for one UPDATE only and is released before
     * the twins are inserted. Class ids are reserved in UUID order to keep concurrent stages from deadlocking.
     * Price: numbers of a stage that fails afterwards are skipped.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Throwable.class)
    public void reserveClassNumbers(Map<UUID, List<TwinEntity>> twinsByClass,
                                    Map<UUID, Map<TwinAliasType, ReservedAlias>> allocatedByTwin,
                                    List<TwinAliasEntity> rows) {
        List<UUID> classIds = new ArrayList<>(twinsByClass.keySet());
        classIds.sort(UUID::compareTo);
        for (UUID classId : classIds) {
            List<TwinEntity> twins = twinsByClass.get(classId);
            CounterBlock block = twinAliasCounterDao.reserveClassNumbers(classId, twins.size());
            assignNumbers(twins, C, block, allocatedByTwin, rows);
        }
    }

    /**
     * Reserves D-numbers of every domain of the stage. Runs in its own short transaction on purpose: the
     * {@code domain_alias_register} row is the hottest counter (shared by all classes and business accounts), so its
     * lock is held for one UPDATE only and is released before the twins are inserted. The {@code domain} row itself
     * is not updated, so attachment deletes do not block this reservation. Price: numbers of a stage that fails
     * afterwards are skipped.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Throwable.class)
    public void reserveDomainNumbers(Map<UUID, List<TwinEntity>> twinsByDomain,
                                     Map<UUID, Map<TwinAliasType, ReservedAlias>> allocatedByTwin,
                                     List<TwinAliasEntity> rows) {
        for (Map.Entry<UUID, List<TwinEntity>> entry : twinsByDomain.entrySet()) {
            CounterBlock block = twinAliasCounterDao.reserveDomainNumbers(entry.getKey(), entry.getValue().size());
            assignNumbers(entry.getValue(), D, block, allocatedByTwin, rows);
        }
    }

    private void assignNumbers(List<TwinEntity> twins, TwinAliasType type, CounterBlock block,
                               Map<UUID, Map<TwinAliasType, ReservedAlias>> allocatedByTwin,
                               List<TwinAliasEntity> rows) {
        long number = block.lastNumber() - twins.size() + 1;
        for (TwinEntity twin : twins) {
            String value = aliasValue(block.key(), type, number);
            ReservedAlias reserved = new ReservedAlias(number, value);
            allocatedByTwin.get(twin.getId()).put(type, reserved);
            rows.add(newAliasRow(twin, type, value, number));
            number++;
        }
    }

    /**
     * Same format as the DB used before: {@code upper(key) + '-' + type + number}, e.g. {@code TOOL-B224}.
     */
    static String aliasValue(String counterKey, TwinAliasType type, long number) {
        return counterKey.toUpperCase() + "-" + type.name() + number;
    }

    private TwinAliasEntity newAliasRow(TwinEntity twin, TwinAliasType type, String value, Long number) {
        TwinClassEntity twinClass = twin.getTwinClass();
        // inserted with plain JDBC (no @PrePersist), so the id is generated here
        TwinAliasEntity alias = new TwinAliasEntity()
                .setId(UuidUtils.generate())
                .setAlias(value)
                .setAliasTypeId(type)
                .setTwinId(twin.getId())
                // every system alias is unique inside its domain: B rows used to be written without the domain,
                // which made twin_alias_b_k index useless for them
                .setDomainId(twinClass.getDomainId())
                .setCounter(number == null ? null : Math.toIntExact(number))
                .setCreatedAt(new Timestamp(System.currentTimeMillis()));
        if (type == B)
            alias.setBusinessAccountId(twin.getOwnerBusinessAccountId());
        return alias;
    }

    private static boolean isSystemAliasSupported(OwnerType ownerType) {
        return ownerType == OwnerType.DOMAIN || ownerType == OwnerType.DOMAIN_BUSINESS_ACCOUNT || ownerType == OwnerType.DOMAIN_USER;
    }

    /**
     * Key of the B counter row ({@code twin_business_account_alias_counter_uniq}).
     */
    private record BusinessAccountClass(UUID businessAccountId, UUID twinClassId) {
    }

    /**
     * Step 2 of alias creation: inserts the rows prepared by {@link #defineMainAliases(TwinCreateStage)} and
     * attaches them to the saved twins (keyed by alias id). Must run inside the creation transaction.
     *
     * @return all inserted rows (empty when the twins got no aliases)
     */
    public List<TwinAliasEntity> createAliases(List<TwinAliasEntity> rows, Collection<TwinEntity> savedTwins) {
        List<TwinAliasEntity> safeRows = rows == null ? List.of() : rows;
        if (!safeRows.isEmpty())
            twinAliasCounterDao.insertAliases(safeRows);
        Map<UUID, List<TwinAliasEntity>> rowsByTwin = new HashMap<>();
        for (TwinAliasEntity row : safeRows)
            rowsByTwin.computeIfAbsent(row.getTwinId(), k -> new ArrayList<>()).add(row);
        for (TwinEntity twin : savedTwins)
            twin.setTwinAliases(new Kit<>(rowsByTwin.getOrDefault(twin.getId(), List.of()), TwinAliasEntity::getId));
        return safeRows;
    }

    public void forceDeleteAliasCounters(UUID businessAccountId) throws ServiceException {
        ApiUser apiUser = authService.getApiUser();
        UUID domainId = apiUser.getDomainId();
        List<UUID> aliasToDelete = twinAliasRepository.findAllByBusinessAccountIdAndDomainId(businessAccountId, domainId);
        entitySmartService.deleteAllAndLog(aliasToDelete, twinAliasRepository);
    }

    public void loadTwin(TwinAliasEntity src) throws ServiceException {
        loadTwin(Collections.singletonList(src));
    }

    public void loadTwin(Collection<TwinAliasEntity> srcCollection) throws ServiceException {
        twinService.load(srcCollection,
                TwinAliasEntity::getTwinId,
                TwinAliasEntity::getTwin,
                TwinAliasEntity::setTwin);
    }
}
