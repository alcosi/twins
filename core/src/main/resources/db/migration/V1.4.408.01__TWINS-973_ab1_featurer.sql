-- TwinValidatorTwinInstanceOfClass (id 1625, type 16): current twin belongs to given classIds.
-- Also rename 1613 TwinValidatorTwinOfTwinClass -> TwinValidatorTwinOfTwinClassExists
-- (existence check; the old name was easy to confuse with instance-of).

INSERT INTO featurer (id, featurer_type_id, class, name, description, deprecated)
VALUES (1625::integer, 16::integer, '', '', '', DEFAULT)
ON CONFLICT DO NOTHING;

UPDATE featurer
SET class = 'org.twins.core.featurer.twin.validator.TwinValidatorTwinOfTwinClassExists',
    name = 'Twin of twin classes exists',
    description = 'Validates that any twins of the given twin classes exist in the searchable scope'
WHERE id = 1613;
