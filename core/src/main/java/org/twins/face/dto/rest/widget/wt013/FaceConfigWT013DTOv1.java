package org.twins.face.dto.rest.widget.wt013;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.twins.face.dto.rest.widget.FaceConfigWidgetDTOv1;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
@Schema(name = "FaceConfigWT013v1")
public class FaceConfigWT013DTOv1 extends FaceConfigWidgetDTOv1 {
    @Schema(description = "widget key")
    public String key;

    @Schema(description = "widget label, empty falls back to FE default \"Members\"")
    public String label;

    @Schema(description = "configured space role user search id; the members table rows are fetched via /private/space_role_user/search/{searchId}/v1 with params = spaceRoleUserSearchParams")
    public UUID spaceRoleUserSearchId;

    @Schema(description = "space role user search named params values — the ready-to-re-send members search context: the FE passes this map as params without changes; the pointed twin restriction is already applied here by the backend")
    public Map<String, String> spaceRoleUserSearchParams;

    @Schema(description = "configured space role search id feeding the \"add user to role\" role options (the pointed twin — the space where a user is added in the new role); options are fetched via /private/space_role/search/{searchId}/v1 with params = spaceRoleSearchParams")
    public UUID spaceRoleSearchId;

    @Schema(description = "space role search named params values — the ready-to-re-send context of the role options search: the FE passes this map as params without changes")
    public Map<String, String> spaceRoleSearchParams;

    @Schema(description = "configured user search id feeding the \"add user to role\" user options; options are fetched via /private/user/search/{searchId}/v1 with params = userSearchParams. Adding goes via POST /private/space/{spaceId}/role/{roleId}/users/manage/v1 with spaceId = pointedTwinId. The add permission will be gated by the twin action SPACE_ROLE_MEMBER_MANAGE (a separate ticket); until the action exists the add control is rendered without a permission check")
    public UUID userSearchId;

    @Schema(description = "user search named params values — the ready-to-re-send context of the user options search: the FE passes this map as params without changes")
    public Map<String, String> userSearchParams;

    @Schema(description = "styles, converted to css classes")
    public Set<String> styleClasses;
}
