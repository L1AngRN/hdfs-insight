package com.hdfsmanager.file.dto;

public class RenameFileRequest {

    private String sourcePath;
    private String newName;

    public RenameFileRequest() {
    }

    public RenameFileRequest(String sourcePath, String newName) {
        this.sourcePath = sourcePath;
        this.newName = newName;
    }

    public String getSourcePath() {
        return sourcePath;
    }

    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath;
    }

    public String getNewName() {
        return newName;
    }

    public void setNewName(String newName) {
        this.newName = newName;
    }
}