package org.twins.face.service.widget;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.cambium.common.exception.ServiceException;
import org.cambium.common.kit.Kit;
import org.cambium.service.EntitySmartService;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.repository.CrudRepository;
import org.springframework.stereotype.Service;
import org.twins.core.domain.face.FaceConfigPointed;
import org.twins.core.service.face.FacePointedService;
import org.twins.core.service.face.FaceService;
import org.twins.face.dao.widget.wt011.*;
import org.twins.face.domain.widget.wt011.FaceWT011ColumnConfig;
import org.twins.face.domain.widget.wt011.FaceWT011Config;
import org.twins.face.domain.widget.wt011.FaceWT011RowConfig;
import org.twins.face.domain.widget.wt011.FaceWT011SectionConfig;

import java.util.*;
import java.util.function.Function;

@Slf4j
@Service
@Lazy
@RequiredArgsConstructor
public class FaceWT011Service extends FacePointedService<FaceWT011Entity, FaceWT011Config> {

    private final FaceWT011Repository faceWT011Repository;
    private final FaceWT011ColumnRepository faceWT011ColumnRepository;
    private final FaceService faceService;
    private final FaceWT011ColumnService faceWT011ColumnService;
    private final FaceWT011SectionService faceWT011SectionService;
    private final FaceWT011RowService faceWT011RowService;
    private final FaceWT011FieldService faceWT011FieldService;

    @Override
    public CrudRepository<FaceWT011Entity, UUID> entityRepository() {
        return faceWT011Repository;
    }

    @Override
    public Function<FaceWT011Entity, UUID> entityGetIdFunction() {
        return FaceWT011Entity::getId;
    }

    @Override
    public boolean isEntityReadDenied(FaceWT011Entity entity, EntitySmartService.ReadPermissionCheckMode readPermissionCheckMode) throws ServiceException {
        if (entity.getFace() == null)
            entity.setFace(findFaceForReadCheck(entity.getFaceId()));
        return faceService.isEntityReadDenied(entity.getFace(), readPermissionCheckMode);
    }

    @Override
    public boolean validateEntity(FaceWT011Entity entity, EntitySmartService.EntityValidateMode entityValidateMode) throws ServiceException {
        return true;
    }

    @Override
    public List<FaceWT011Entity> getVariants(UUID of) {
        return faceWT011Repository.findByFaceId(of);
    }

    /**
     * Resolves the WT011 widget config for the current request context — the model the widget mapper converts:
     * the pointed config row with its column tree — the columns valid for the twin, each with its sections, each
     * with its rows, each with its fields. The widget mapper receives it ready and evaluates nothing.
     */
    public FaceWT011Config getConfig(UUID faceId, UUID currentTwinId) throws ServiceException {
        FaceConfigPointed<FaceWT011Entity> faceConfigRootPointed = findPointedFace(faceId, currentTwinId);
        FaceWT011Entity widget = faceConfigRootPointed.getConfigEntity();
        loadColumns(widget);
        FaceWT011Config config = new FaceWT011Config();
        config.setColumns(columnConfigs(widget.getColumns()));
        config.setConfigEntity(widget);
        config.setTargetTwin(faceConfigRootPointed.getTargetTwin());
        return config;
    }

    /**
     * Resolves one level of columns: the rows valid for the twin, sorted by order, with the sections kit — one
     * query for the whole level — and the level below resolved the same way.
     */
    private List<FaceWT011ColumnConfig> columnConfigs(Kit<FaceWT011ColumnEntity, UUID> columns) throws ServiceException {
        List<FaceWT011ColumnEntity> validColumns = faceWT011ColumnService.filterVariantsSorted(columns);
        faceWT011ColumnService.loadSections(validColumns);
        List<FaceWT011ColumnConfig> columnConfigs = new ArrayList<>(validColumns.size());
        for (FaceWT011ColumnEntity column : validColumns)
            columnConfigs.add(new FaceWT011ColumnConfig()
                    .setConfigEntity(column)
                    .setSections(sectionConfigs(column.getSections())));
        return columnConfigs;
    }

    /**
     * Resolves one level of sections of a column: the rows valid for the twin, sorted by order, with the row kits
     * — one query for the whole level — and the level below resolved the same way.
     */
    private List<FaceWT011SectionConfig> sectionConfigs(Kit<FaceWT011SectionEntity, UUID> sections) throws ServiceException {
        List<FaceWT011SectionEntity> validSections = faceWT011SectionService.filterVariantsSorted(sections);
        faceWT011SectionService.loadRows(validSections);
        List<FaceWT011SectionConfig> sectionConfigs = new ArrayList<>(validSections.size());
        for (FaceWT011SectionEntity section : validSections)
            sectionConfigs.add(new FaceWT011SectionConfig()
                    .setConfigEntity(section)
                    .setRows(rowConfigs(section.getRows())));
        return sectionConfigs;
    }

    /**
     * Resolves one level of rows of a section: the rows valid for the twin, sorted by order, with the field kits
     * — one query for the whole level — and the plain field rows of every row filtered for the twin.
     */
    private List<FaceWT011RowConfig> rowConfigs(Kit<FaceWT011RowEntity, UUID> rows) throws ServiceException {
        List<FaceWT011RowEntity> validRows = faceWT011RowService.filterVariantsSorted(rows);
        faceWT011RowService.loadFields(validRows);
        List<FaceWT011RowConfig> rowConfigs = new ArrayList<>(validRows.size());
        for (FaceWT011RowEntity row : validRows)
            rowConfigs.add(new FaceWT011RowConfig()
                    .setConfigEntity(row)
                    .setFields(faceWT011FieldService.filterVariantsSorted(row.getFields())));
        return rowConfigs;
    }

    public void loadColumns(FaceWT011Entity src) {
        loadColumns(Collections.singletonList(src));
    }

    public void loadColumns(Collection<FaceWT011Entity> srcList) {
        loadKit(srcList,
                FaceWT011Entity::getId,
                FaceWT011Entity::getColumns,
                FaceWT011Entity::setColumns,
                faceWT011ColumnRepository::findByFaceWT011IdInAndActiveTrue,
                FaceWT011ColumnEntity::getId,
                FaceWT011ColumnEntity::getFaceWT011Id,
                FaceWT011ColumnEntity::setFaceWT011);
    }
    @Override
    public FaceWT011Config createConfig() {
        return new FaceWT011Config();
    }
}
