package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;

public interface BenchmarkService {

    BenchmarkResponse runLogLevelBenchmark(BenchmarkRequest request);
}
