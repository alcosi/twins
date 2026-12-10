package org.cambium.common.date;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

@Data
@Accessors(chain = true)
public class DateRange {
    private LocalDate from;
    private LocalDate to;

    public DateRange copy() {
        return new DateRange().setFrom(from).setTo(to);
    }
}
