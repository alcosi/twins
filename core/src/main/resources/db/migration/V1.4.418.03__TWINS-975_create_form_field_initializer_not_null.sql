-- Face WT001: the initializer of a create form field row is NOT NULL (TWINS-975).
--
-- Every row of face_wt001_create_form_field names its FieldInitializer featurer explicitly: a row without a
-- preset names the null initializer (5301, FieldInitializerNull). Rows saved without an initializer are set to
-- it before the constraint. The column is created nullable by V1.4.413.03__TWINS-975_wt001_create_form.sql.

UPDATE face_wt001_create_form_field
   SET field_initializer_featurer_id = 5301
 WHERE field_initializer_featurer_id IS NULL;

ALTER TABLE face_wt001_create_form_field
    ALTER COLUMN field_initializer_featurer_id SET NOT NULL;
