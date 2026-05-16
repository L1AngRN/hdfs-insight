package com.hdfsmanager.directoryanalysis.dto;

public class CountStatResponse {

    private final String name;
    private final long count;

    public CountStatResponse(String name, long count) {
        this.name = name;
        this.count = count;
    }

    public String getName() {
        return name;
    }

    public long getCount() {
        return count;
    }
}
