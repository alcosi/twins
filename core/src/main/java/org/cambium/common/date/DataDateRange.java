package org.cambium.common.date;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

@Data
@Accessors(chain = true)
public class DataDateRange {
    private LocalDate from;
    private LocalDate to;

    public DataDateRange copy() {
        return new DataDateRange().setFrom(from).setTo(to);
    }
}
