package com.hdfsmanager.metadata.dto;

import java.time.Instant;
import java.util.Map;

public class MetadataHistoryEntry {

    private final String rowKey;
    private final String path;
    private final Instant capturedAt;
    private final Map<String, String> fields;

    public MetadataHistoryEntry(String rowKey, String path, Instant capturedAt, Map<String, String> fields) {
        this.rowKey = rowKey;
        this.path = path;
        this.capturedAt = capturedAt;
        this.fields = fields;
    }

    public String getRowKey() { return rowKey; }
    public String getPath() { return path; }
    public Instant getCapturedAt() { return capturedAt; }
    public Map<String, String> getFields() { return fields; }
}
