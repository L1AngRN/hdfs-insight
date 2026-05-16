package com.hdfsmanager.filebrowser.service;

import com.hdfsmanager.filebrowser.dto.DirectorySummaryResponse;
import com.hdfsmanager.filebrowser.dto.FileMetadataResponse;

import java.util.List;

public interface FileBrowserService {

    List<FileMetadataResponse> list(String path);

    FileMetadataResponse detail(String path);

    DirectorySummaryResponse summary(String path);
}
