package org.twins.core.service.space;

import io.github.breninsul.logging.aspect.JavaLoggingLevel;
import io.github.breninsul.logging.aspect.annotation.LogExecutionTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.service.EntitySecureFindServiceImpl;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.dao.space.SpaceEntity;
import org.twins.core.dao.space.SpaceRepository;
import org.twins.core.dao.twin.TwinAliasEntity;
import org.twins.core.dao.twin.TwinEntity;
import org.twins.core.domain.TwinChangesCollector;
import org.twins.core.enums.twin.TwinAliasType;
import org.twins.core.service.TwinsEntitySecureFindService;
import org.twins.core.service.permission.PermissionSchemaService;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.function.Function;

/**
 * The space register ({@code space} table): one row per space twin, i.e. a twin of a class with
 * {@code alias_space = true}. The row is created together with the space twin ({@link #createSpaces}), so every
 * space twin has one. It carries the schemas of the space and the S alias register ({@code alias_counter}),
 * the latter is maintained by native SQL only ({@code TwinAliasCounterDao.reserveSpaceNumbers}).
 */
@Lazy
@Slf4j
@Service
@Lazy
@LogExecutionTime(logPrefix = "LONG EXECUTION TIME:", logIfTookMoreThenMs = 2 * 1000, level = JavaLoggingLevel.WARNING)
@RequiredArgsConstructor
public class SpaceService extends TwinsEntitySecureFindService<SpaceEntity> {
    private final SpaceRepository spaceRepository;

    @Lazy
    private final PermissionSchemaService permissionSchemaService;

    @Override
    public CrudRepository<SpaceEntity, UUID> entityRepository() {
        return spaceRepository;
    }

    @Override
    public Function<SpaceEntity, UUID> entityGetIdFunction() {
        return SpaceEntity::getTwinId;
    }

    @Override
    public boolean isEntityReadDenied(SpaceEntity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        // access to a space is decided on its twin (the space twin is a regular twin), the register row itself is not guarded
        return false;
    }

    @Override
    public boolean validateEntity(SpaceEntity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    /**
     * Puts the register rows of the space twins among the given twins into the collector: one
     * {@link SpaceEntity} per twin of a class with {@code alias_space = true}. Call it before
     * {@code TwinChangesService.applyChanges} of the creation: the twins are flushed first ({@code space.twin_id}
     * is an FK), the register rows are saved right after them, and the children of the space created by the later
     * stages already find the row when they reserve their S numbers.
     *
     * @param aliasRows alias rows prepared for the same twins ({@code TwinAliasService.defineMainAliases}): the key
     *                  of the space is taken from the aliases of the space twin, see {@link #spaceKey}
     */
    public void createSpaces(Collection<TwinEntity> twins, Collection<TwinAliasEntity> aliasRows, TwinChangesCollector twinChangesCollector) {
        for (TwinEntity twin : twins) {
            if (!Boolean.TRUE.equals(twin.getTwinClass().getAliasSpace()))
                continue;
            SpaceEntity space = new SpaceEntity();
            space.setTwinId(twin.getId());
            space.setKey(spaceKey(twin, aliasRows));
            twinChangesCollector.add(space);
        }
    }

    /**
     * Key of the space: the prefix of the S aliases of the twins inside it ({@code <KEY>-S<N>}). It is the main
     * alias of the space twin when that is a domain-unique system alias (D or C); otherwise the D alias of the space
     * twin: a B alias is unique only inside its business account and a custom generator value is not guaranteed to be
     * unique at all, while S aliases are unique per domain ({@code twin_alias_d_c_s}). A twin without any alias row
     * (owner type without system aliases) gets the full id in hex as the key: a shorter slice of the id is not unique
     * (twins created in the same millisecond share the time prefix of a v7 id, seeded id ranges differ in one
     * segment only), and two spaces with the same key would produce the same S alias values.
     */
    public static String spaceKey(TwinEntity spaceTwin, Collection<TwinAliasEntity> aliasRows) {
        String mainAlias = spaceTwin.getMainAlias();
        String domainAlias = null;
        String classAlias = null;
        for (TwinAliasEntity row : aliasRows) {
            if (!row.getTwinId().equals(spaceTwin.getId()))
                continue;
            if (row.getAliasTypeId() == TwinAliasType.D)
                domainAlias = row.getAlias();
            else if (row.getAliasTypeId() == TwinAliasType.C)
                classAlias = row.getAlias();
        }
        if (mainAlias != null && (mainAlias.equals(domainAlias) || mainAlias.equals(classAlias)))
            return mainAlias;
        if (domainAlias != null)
            return domainAlias;
        return spaceTwin.getId().toString().replace("-", "").toUpperCase();
    }

    public void loadPermissionSchema(SpaceEntity src) throws ServiceException {
        if (src == null || src.getPermissionSchema() != null)
            return;
        loadPermissionSchema(Collections.singletonList(src));
    }

    public void loadPermissionSchema(Collection<SpaceEntity> srcCollection) throws ServiceException {
        permissionSchemaService.load(srcCollection,
                SpaceEntity::getPermissionSchemaId,
                SpaceEntity::getPermissionSchema,
                SpaceEntity::setPermissionSchema);
    }
}
