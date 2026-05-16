package com.hdfsmanager.directoryanalysis.service;

import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisRequest;
import com.hdfsmanager.directoryanalysis.dto.DirectoryAnalysisTaskResponse;

public interface DirectoryAnalysisService {

    DirectoryAnalysisTaskResponse createTask(DirectoryAnalysisRequest request);

    DirectoryAnalysisTaskResponse getTask(String taskId);
}
