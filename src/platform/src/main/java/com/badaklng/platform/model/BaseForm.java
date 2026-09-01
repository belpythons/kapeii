package com.badaklng.platform.model;

import java.util.HashMap;
import java.util.Map;

import lombok.Data;

@Data
public abstract class BaseForm {

    private String action;

    // ---- DataTables server-side parameters (matches actual POST payload) ----
    private int draw;
    private int start = 0;
    private int length = 20;
    private Map<String, String> search = new HashMap<>();
    // private DtSearch search = new DtSearch();

    // /** Binds search[value] and search[regex] sent by DataTables. */
    // @Data
    // public static class DtSearch {
    // private String value;
    // private boolean regex;
    // }
}
