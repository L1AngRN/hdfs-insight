package com.hdfsmanager.metadata.service;

import com.hdfsmanager.metadata.dto.DirectoryAnalysisSnapshot;
import com.hdfsmanager.metadata.dto.FileMetadataSnapshot;
import com.hdfsmanager.metadata.dto.LogLevelSnapshot;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;

import java.util.List;

public interface HBaseMetadataService {

    boolean isEnabled();

    void saveFileMetadata(FileMetadataSnapshot snapshot);

    void saveDirectoryAnalysis(DirectoryAnalysisSnapshot snapshot);

    void saveLogLevelStat(LogLevelSnapshot snapshot);

    List<MetadataHistoryEntry> queryFileMetadataHistory(String path, int limit);

    List<MetadataHistoryEntry> queryDirectoryAnalysisHistory(String path, int limit);

    List<MetadataHistoryEntry> queryLogLevelHistory(String path, int limit);
}
