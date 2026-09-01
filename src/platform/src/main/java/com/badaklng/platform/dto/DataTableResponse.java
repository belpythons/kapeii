package com.badaklng.platform.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;

import java.util.Collections;
import java.util.List;

@Getter
public class DataTableResponse<T> {

    private final int    draw;
    private final long   recordsTotal;
    private final long   recordsFiltered;
    private final List<T> data;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String error;

    /** Success response. */
    public DataTableResponse(int draw, long recordsTotal, long recordsFiltered, List<T> data) {
        this(draw, recordsTotal, recordsFiltered, data, null);
    }

    /** Full constructor (success + error path). */
    public DataTableResponse(int draw, long recordsTotal, long recordsFiltered, List<T> data, String error) {
        this.draw            = draw;
        this.recordsTotal    = recordsTotal;
        this.recordsFiltered = recordsFiltered;
        this.data            = data;
        this.error           = error;
    }

    /** Factory for error responses — DataTables will display the message in the table. */
    public static <T> DataTableResponse<T> error(int draw, String message) {
        return new DataTableResponse<>(draw, 0, 0, Collections.emptyList(), message);
    }
}
