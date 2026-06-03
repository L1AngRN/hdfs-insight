package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelStatResponse;
import com.hdfsmanager.loganalysis.service.LogAnalysisService;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkJobStatus;
import com.hdfsmanager.spark.service.SparkJobService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class BenchmarkServiceImpl implements BenchmarkService {

    private static final Logger LOG = LoggerFactory.getLogger(BenchmarkServiceImpl.class);
    private static final long DEFAULT_POLL_INTERVAL_MS = 3000L;
    private static final long DEFAULT_POLL_TIMEOUT_MS = 10L * 60L * 1000L;

    private final LogAnalysisService logAnalysisService;
    private final ObjectProvider<SparkJobService> sparkJobServiceProvider;

    public BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                                ObjectProvider<SparkJobService> sparkJobServiceProvider) {
        this.logAnalysisService = logAnalysisService;
        this.sparkJobServiceProvider = sparkJobServiceProvider;
    }

    @Override
    public BenchmarkResponse runLogLevelBenchmark(BenchmarkRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Benchmark request must not be empty");
        }
        String inputPath = request.getInputPath();
        if (inputPath == null || inputPath.trim().isEmpty()) {
            throw new HdfsOperationException("Benchmark input path must not be empty");
        }

        BenchmarkResponse.SingleMachineResult singleMachine = runSingleMachine(inputPath, request.getMaxBytes());
        BenchmarkResponse.DistributedResult distributed = null;
        boolean runSpark = request.getRunSpark() == null || request.getRunSpark();
        if (runSpark) {
            distributed = runDistributed(inputPath, request.getOutputPath());
        }

        Double speedup = null;
        if (distributed != null && distributed.getDurationMs() > 0 && singleMachine.getDurationMs() > 0) {
            speedup = (double) singleMachine.getDurationMs() / (double) distributed.getDurationMs();
        }

        long fileSize = singleMachine.getLineCount() > 0 ? -1 : 0;
        return new BenchmarkResponse(inputPath, fileSize, fileSize, singleMachine, distributed, speedup, Instant.now());
    }

    private BenchmarkResponse.SingleMachineResult runSingleMachine(String inputPath, Long maxBytes) {
        long startedAt = System.currentTimeMillis();
        try {
            LogLevelAnalysisResponse response = logAnalysisService.analyzeLevels(inputPath, maxBytes, "tail");
            long durationMs = System.currentTimeMillis() - startedAt;
            Map<String, Long> levelCounts = new LinkedHashMap<>();
            long total = 0L;
            for (LogLevelStatResponse stat : response.getLevels()) {
                levelCounts.put(stat.getLevel(), stat.getCount());
                total += stat.getCount();
            }
            return new BenchmarkResponse.SingleMachineResult(durationMs, total, levelCounts, null);
        } catch (RuntimeException exception) {
            long durationMs = System.currentTimeMillis() - startedAt;
            LOG.warn("Single-machine benchmark failed: {}", exception.getMessage());
            return new BenchmarkResponse.SingleMachineResult(durationMs, 0L, new LinkedHashMap<>(),
                    exception.getMessage());
        }
    }

    private BenchmarkResponse.DistributedResult runDistributed(String inputPath, String outputPath) {
        SparkJobService sparkJobService = sparkJobServiceProvider.getIfAvailable();
        if (sparkJobService == null || !sparkJobService.isEnabled()) {
            return new BenchmarkResponse.DistributedResult(null, null, 0L, "DISABLED",
                    "Spark service is disabled");
        }
        if (outputPath == null || outputPath.trim().isEmpty()) {
            return new BenchmarkResponse.DistributedResult(null, null, 0L, "FAILED",
                    "Spark output path must not be empty");
        }
        SparkJobRequest sparkRequest = new SparkJobRequest();
        sparkRequest.setInputPath(inputPath);
        sparkRequest.setOutputPath(outputPath);
        sparkRequest.setWriteToHBase(Boolean.TRUE);

        SparkJobResponse submitted;
        try {
            submitted = sparkJobService.submitLogLevelJob(sparkRequest);
        } catch (RuntimeException exception) {
            return new BenchmarkResponse.DistributedResult(null, null, 0L, "FAILED",
                    exception.getMessage());
        }

        SparkJobResponse latest = waitForCompletion(sparkJobService, submitted.getJobId());
        return new BenchmarkResponse.DistributedResult(latest.getJobId(), latest.getYarnAppId(),
                latest.getDurationMs(), latest.getStatus().name(), latest.getErrorMessage());
    }

    private SparkJobResponse waitForCompletion(SparkJobService service, String jobId) {
        long deadline = System.currentTimeMillis() + DEFAULT_POLL_TIMEOUT_MS;
        SparkJobResponse latest = service.getJob(jobId);
        while (latest.getStatus() == SparkJobStatus.PENDING || latest.getStatus() == SparkJobStatus.RUNNING) {
            if (System.currentTimeMillis() > deadline) {
                LOG.warn("Spark job {} did not complete within timeout", jobId);
                break;
            }
            try {
                Thread.sleep(DEFAULT_POLL_INTERVAL_MS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
            latest = service.getJob(jobId);
        }
        return latest;
    }
}
