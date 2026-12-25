-- Scalar values of on-fly calculated sums, for numeric range search.
-- Missing aggregates are 0, the same value the list shows.

CREATE OR REPLACE FUNCTION twin_field_calc_sum_by_link_value(
    p_twin_id uuid,
    p_src_else_dst boolean,
    p_status_ids text,
    p_class_ids text,
    p_field_ids text,
    p_link_ids text,
    p_status_exclude boolean
) RETURNS numeric
LANGUAGE sql
STABLE
AS $$
    SELECT COALESCE((
        SELECT total
        FROM twin_field_decimal_calc_sum_by_link(
            ARRAY[p_twin_id],
            p_src_else_dst,
            string_to_array(COALESCE(p_status_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_class_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_field_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_link_ids, ''), ',')::uuid[],
            COALESCE(p_status_exclude, false)
        )
        LIMIT 1
    ), 0);
$$;

CREATE OR REPLACE FUNCTION twin_field_calc_sum_by_link_flavor_value(
    p_twin_id uuid,
    p_link_ids text,
    p_field_id_by_flavor text,
    p_src_else_dst boolean,
    p_status_ids text,
    p_class_ids text,
    p_status_exclude boolean,
    p_skip_if_not_found boolean
) RETURNS numeric
LANGUAGE sql
STABLE
AS $$
    SELECT COALESCE((
        SELECT calc
        FROM twin_field_decimal_calc_sum_by_link_with_twin_flavor(
            ARRAY[p_twin_id],
            string_to_array(COALESCE(p_link_ids, ''), ',')::uuid[],
            CAST(p_field_id_by_flavor AS jsonb),
            p_src_else_dst,
            string_to_array(COALESCE(p_status_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_class_ids, ''), ',')::uuid[],
            COALESCE(p_status_exclude, false),
            COALESCE(p_skip_if_not_found, true)
        )
        LIMIT 1
    ), 0);
$$;

CREATE OR REPLACE FUNCTION twin_field_calc_sum_children_of_linked_value(
    p_twin_id uuid,
    p_src_else_dst boolean,
    p_linked_status_ids text,
    p_linked_class_ids text,
    p_linked_status_exclude boolean,
    p_link_ids text,
    p_children_class_ids text,
    p_children_status_ids text,
    p_children_status_exclude boolean,
    p_field_ids text
) RETURNS numeric
LANGUAGE sql
STABLE
AS $$
    SELECT COALESCE((
        SELECT total
        FROM twin_field_decimal_calc_sum_children_of_linked(
            ARRAY[p_twin_id],
            p_src_else_dst,
            string_to_array(COALESCE(p_linked_status_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_linked_class_ids, ''), ',')::uuid[],
            COALESCE(p_linked_status_exclude, false),
            string_to_array(COALESCE(p_link_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_children_class_ids, ''), ',')::uuid[],
            string_to_array(COALESCE(p_children_status_ids, ''), ',')::uuid[],
            COALESCE(p_children_status_exclude, false),
            string_to_array(COALESCE(p_field_ids, ''), ',')::uuid[]
        )
        LIMIT 1
    ), 0);
$$;
