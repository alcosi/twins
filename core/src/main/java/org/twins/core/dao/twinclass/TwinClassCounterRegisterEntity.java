package org.twins.core.dao.twinclass;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.experimental.Accessors;
import lombok.experimental.FieldNameConstants;

import java.util.UUID;

/**
 * Materialized instance count of a twin class. The row is created by the twin_class insert trigger
 * and maintained by twin insert/delete triggers, so Hibernate must never write it.
 */
@Entity
@Table(name = "twin_class_counter_register")
@Data
@Accessors(chain = true)
@FieldNameConstants
public class TwinClassCounterRegisterEntity {
    @Id
    @Column(name = "twin_class_id")
    private UUID twinClassId;

    @Column(name = "twin_counter", nullable = false)
    private Integer twinCounter;
}
