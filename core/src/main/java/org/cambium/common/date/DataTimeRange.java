package org.cambium.common.date;

import lombok.Data;
import lombok.experimental.Accessors;

import java.sql.Timestamp;

@Data
@Accessors(chain = true)
public class DataTimeRange {
    private Timestamp from;
    private Timestamp to;

    public DataTimeRange copy() {
        return new DataTimeRange().setFrom(from).setTo(to);
    }
}
