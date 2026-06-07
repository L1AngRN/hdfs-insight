package com.hdfsmanager.loganalysis.service;

import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;

public interface LogAnalysisService {

    LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample);

    LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample, boolean persistToHBase);
}
