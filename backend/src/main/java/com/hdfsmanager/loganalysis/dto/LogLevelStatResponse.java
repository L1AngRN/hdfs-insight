package com.hdfsmanager.loganalysis.dto;

public class LogLevelStatResponse {

    private final String level;
    private final long count;

    public LogLevelStatResponse(String level, long count) {
        this.level = level;
        this.count = count;
    }

    public String getLevel() {
        return level;
    }

    public long getCount() {
        return count;
    }
}
