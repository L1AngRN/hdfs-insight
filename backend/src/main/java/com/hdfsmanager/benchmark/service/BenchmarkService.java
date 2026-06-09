package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;

import java.util.List;

public interface BenchmarkService {

    BenchmarkResponse runLogLevelBenchmark(BenchmarkRequest request);

    BenchmarkResponse getBenchmark(String benchmarkId);

    List<MetadataHistoryEntry> queryBenchmarkHistory(String path, int limit);
}
