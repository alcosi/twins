package org.twins.core.dto.rest.twinclass;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import org.twins.core.dto.rest.DTOExamples;
import org.twins.core.dto.rest.i18n.I18nHasTranslation;
import org.twins.core.dto.rest.i18n.I18nSaveDTOv1;
import org.twins.core.enums.twinclass.OwnerType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Data
@Accessors(chain = true)
@Schema(name =  "TwinClassCreateV1")
public class TwinClassCreateDTOv1 {
    @NotBlank
    @Schema(description = "unique key within the domain", example = DTOExamples.TWIN_CLASS_KEY)
    public String key;

    @NotNull
    @I18nHasTranslation
    @Schema(description = "name")
    public I18nSaveDTOv1 nameI18n;

    @Schema(description = "[optional] description")
    public I18nSaveDTOv1 descriptionI18n;

    @Schema(description = "freeze of twin class", example = DTOExamples.TWIN_CLASS_FREEZE_ID)
    public UUID twinClassFreezeId;

    @Schema(description = "[optional] an id of head hunter featurer. The field has a sense only if headTwinClassId filled", example = "")
    public Integer headHunterFeaturerId;

    @Schema(description = "[optional] head hunter featurer params", example = "")
    public HashMap<String, String> headHunterParams;

    @Schema(description = "[optional] an id of alias generator featurer (builds twin.main_alias). Default is used when empty", example = "")
    public Integer aliasGeneratorFeaturerId;

    @Schema(description = "[optional] alias generator featurer params", example = "")
    public HashMap<String, String> aliasGeneratorParams;

    @Schema(description = "[optional] if true, then not twin of given class can be created. Abstract classes must be extended", example = "false")
    public Boolean abstractClass;

    @Schema(description = "[optional] if true then twins of current class can have own permission_schema and this schema will cover children twins", example = "false")
    public Boolean permissionSchemaSpace;

    @Schema(description = "[optional] if true then twins of current class can have own twinflow_schema and this schema will cover children twins", example = "false")
    public Boolean twinflowSchemaSpace;

    @Schema(description = "[optional] if true then twins of current class can have own twin_class_schema and this schema will cover children twins", example = "false")
    public Boolean twinClassSchemaSpace;

    @Schema(description = "[optional] if true then twins of current class must have own alias key and this key will be used to generate alias for children twins", example = "false")
    public Boolean aliasSpace;

    @Schema(description = "[optional] this field helps to set extra permission, needed by users to view twins of given class. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID viewPermissionId;

    @Schema(description = "[optional] this field helps to set extra permission, needed by users to create twins of given class. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID createPermissionId;

    @Schema(description = "[optional] owner typ of class")
    public OwnerType ownerType;

    @Schema(description = "[optional] is assignee required")
    public Boolean assigneeRequired;

    @Schema(description = "[optional] is segment")
    public Boolean segment;

    @Schema(description = "[optional] is unique name")
    public Boolean uniqueName;

    @Schema(description = "[optional] external id")
    public String externalId;

    @Schema(description = "[optional] external properties")
    public Map<String, String> externalProperties;

    @Schema(description = "[optional] External JSON data", example = "{\"key1\": \"value1\", \"key2\": 123}")
    public Map<String, Object> externalJson;

    @Schema(description = "[optional] link to extends class. All fields and links will be valid for current class. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID extendsTwinClassId;

    @Schema(description = "[optional] link to head (parent) class. It should be used in case, when twins of some class can not exist without some parent twin. " +
            "Example: Task and Sub-task. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID headTwinClassId;

    @Schema(description = "[optional] id of linked marker list. Markers in some cases similar to secondary statuses. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID markerDataListId;

    @Schema(description = "[optional] id of linked tags cloud. Tags differ from markers in that new tags can be added to the cloud by the users themselves. " +
            "And the list of markers is configured only by the domain manager. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID tagDataListId;

    @Schema(description = "[optional] id of linked flavor list. Restricts the flavorDataListOptionId that can be set on twins of this class. Use ffffffff-ffff-ffff-ffff-ffffffffffff for nullify value", example = "")
    public UUID flavorDataListId;

    @Schema(description = "[optional] if true - permissions will be created and assign to class (if not specified another permission ids in this dto)")
    public Boolean autoCreatePermissions = false;

    @Schema(description = "[optional] if true - twinflow and status will be created and assign to class")
    public Boolean autoCreateTwinflow = true;

    @Schema(description = "[optional] light icon multipart link. Use multipart://<part_name> to reference a file from the same multipart request")
    public String iconLightLink;

    @Schema(description = "[optional] dark icon multipart link. Use multipart://<part_name> to reference a file from the same multipart request")
    public String iconDarkLink;
}
