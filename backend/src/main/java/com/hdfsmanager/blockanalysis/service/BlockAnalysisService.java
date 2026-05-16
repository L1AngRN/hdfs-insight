package com.hdfsmanager.blockanalysis.service;

import com.hdfsmanager.blockanalysis.dto.FileBlockAnalysisResponse;

public interface BlockAnalysisService {

    FileBlockAnalysisResponse analyzeFileBlocks(String path);
}
