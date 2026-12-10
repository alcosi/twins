package org.twins.core.dto.rest;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

@Data
@Schema(name = "DataDateRangeV1")
public class DataDateRangeDTOv1 {
    @JsonFormat(pattern = DTOConfig.DATE_ONLY_FORMAT)
    @Schema(description = "date from", example = DTOExamples.LOCAL_DATE)
    public LocalDate from;

    @JsonFormat(pattern = DTOConfig.DATE_ONLY_FORMAT)
    @Schema(description = "date to", example = DTOExamples.LOCAL_DATE)
    public LocalDate to;
}
