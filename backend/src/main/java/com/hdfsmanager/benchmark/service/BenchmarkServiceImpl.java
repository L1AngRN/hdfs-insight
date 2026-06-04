package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelStatResponse;
import com.hdfsmanager.loganalysis.service.LogAnalysisService;
import com.hdfsmanager.metadata.dto.BenchmarkSnapshot;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;
import com.hdfsmanager.metadata.service.HBaseMetadataService;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkJobStatus;
import com.hdfsmanager.spark.service.SparkJobService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class BenchmarkServiceImpl implements BenchmarkService {

    private static final Logger LOG = LoggerFactory.getLogger(BenchmarkServiceImpl.class);
    private static final long DEFAULT_POLL_INTERVAL_MS = 3000L;
    private static final long DEFAULT_POLL_TIMEOUT_MS = 10L * 60L * 1000L;
    private static final String BENCHMARK_OUTPUT_BASE_DIR = "/course/spark-output/benchmark";
    private static final DateTimeFormatter OUTPUT_SUFFIX_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneOffset.UTC);

    private final LogAnalysisService logAnalysisService;
    private final ObjectProvider<SparkJobService> sparkJobServiceProvider;
    private final ObjectProvider<HBaseMetadataService> metadataServiceProvider;
    private final ExecutorService executorService;
    private final long pollIntervalMs;
    private final long pollTimeoutMs;

    @Autowired
    public BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                                ObjectProvider<SparkJobService> sparkJobServiceProvider,
                                ObjectProvider<HBaseMetadataService> metadataServiceProvider) {
        this(logAnalysisService, sparkJobServiceProvider, metadataServiceProvider, Executors.newFixedThreadPool(2));
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService) {
        this(logAnalysisService, sparkJobServiceProvider, metadataServiceProvider, executorService,
                DEFAULT_POLL_INTERVAL_MS, DEFAULT_POLL_TIMEOUT_MS);
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService,
                         long pollIntervalMs,
                         long pollTimeoutMs) {
        this.logAnalysisService = logAnalysisService;
        this.sparkJobServiceProvider = sparkJobServiceProvider;
        this.metadataServiceProvider = metadataServiceProvider;
        this.executorService = executorService;
        this.pollIntervalMs = pollIntervalMs;
        this.pollTimeoutMs = pollTimeoutMs;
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

        String benchmarkId = UUID.randomUUID().toString();
        String outputPath = buildBenchmarkOutputPath(inputPath);
        Instant capturedAt = Instant.now();
        BenchmarkResponse response = new BenchmarkResponse(benchmarkId, "RUNNING", inputPath, 0L, 0L,
                new BenchmarkResponse.SingleMachineResult(0L, 0L, new LinkedHashMap<>(), null),
                new BenchmarkResponse.DistributedResult(null, null, outputPath, 0L, "RUNNING", null),
                null, capturedAt);
        persistBenchmark(response);
        executorService.submit(() -> runBenchmarkInBackground(benchmarkId, inputPath, outputPath, request.getMaxBytes(),
                request.getRunSpark() == null || request.getRunSpark(), capturedAt));
        return response;
    }

    @Override
    public List<MetadataHistoryEntry> queryBenchmarkHistory(String path, int limit) {
        HBaseMetadataService metadataService = metadataServiceProvider.getIfAvailable();
        if (metadataService == null || !metadataService.isEnabled()) {
            return Collections.emptyList();
        }
        return normalizeTimedOutRunningHistory(metadataService.queryBenchmarkHistory(path, limit));
    }

    private List<MetadataHistoryEntry> normalizeTimedOutRunningHistory(List<MetadataHistoryEntry> history) {
        if (history == null || history.isEmpty()) {
            return Collections.emptyList();
        }
        Instant now = Instant.now();
        List<MetadataHistoryEntry> normalized = new java.util.ArrayList<>(history.size());
        for (MetadataHistoryEntry entry : history) {
            Map<String, String> fields = entry.getFields();
            if (fields != null && "RUNNING".equals(fields.get("status"))
                    && entry.getCapturedAt() != null
                    && entry.getCapturedAt().plusMillis(pollTimeoutMs).isBefore(now)) {
                Map<String, String> timeoutFields = new LinkedHashMap<>(fields);
                timeoutFields.put("status", "TIMEOUT");
                timeoutFields.put("sparkStatus", "TIMEOUT");
                timeoutFields.put("sparkErrorMessage", "Spark job did not complete within "
                        + (pollTimeoutMs / 1000) + " seconds");
                normalized.add(new MetadataHistoryEntry(entry.getRowKey(), entry.getPath(), entry.getCapturedAt(),
                        timeoutFields));
            } else {
                normalized.add(entry);
            }
        }
        return normalized;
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

    private String buildBenchmarkOutputPath(String inputPath) {
        String fileName = inputPath;
        int slash = fileName.lastIndexOf('/');
        if (slash >= 0 && slash < fileName.length() - 1) {
            fileName = fileName.substring(slash + 1);
        }
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            fileName = fileName.substring(0, dot);
        }
        String safeName = fileName.replaceAll("[^A-Za-z0-9._-]", "-");
        if (safeName.isEmpty()) {
            safeName = "log";
        }
        return BENCHMARK_OUTPUT_BASE_DIR + "/" + safeName + "-" + OUTPUT_SUFFIX_FORMATTER.format(Instant.now());
    }

    private BenchmarkResponse.DistributedResult runDistributed(String inputPath, String outputPath) {
        SparkJobService sparkJobService = sparkJobServiceProvider.getIfAvailable();
        if (sparkJobService == null || !sparkJobService.isEnabled()) {
            return new BenchmarkResponse.DistributedResult(null, null, null, 0L, "DISABLED",
                    "Spark service is disabled");
        }
        SparkJobRequest sparkRequest = new SparkJobRequest();
        sparkRequest.setInputPath(inputPath);
        sparkRequest.setOutputPath(outputPath);
        sparkRequest.setWriteToHBase(Boolean.TRUE);

        SparkJobResponse submitted;
        try {
            submitted = sparkJobService.submitLogLevelJob(sparkRequest);
        } catch (RuntimeException exception) {
            return new BenchmarkResponse.DistributedResult(null, null, null, 0L, "FAILED",
                    exception.getMessage());
        }

        SparkJobResponse latest = waitForCompletion(sparkJobService, submitted.getJobId());
        if (latest.getStatus() == SparkJobStatus.PENDING || latest.getStatus() == SparkJobStatus.RUNNING) {
            String message = "Spark job did not complete within " + (pollTimeoutMs / 1000) + " seconds";
            return new BenchmarkResponse.DistributedResult(latest.getJobId(), latest.getYarnAppId(),
                    latest.getOutputPath(), latest.getDurationMs(), "TIMEOUT", message);
        }
        return new BenchmarkResponse.DistributedResult(latest.getJobId(), latest.getYarnAppId(),
                latest.getOutputPath(), latest.getDurationMs(), latest.getStatus().name(), latest.getErrorMessage());
    }

    private void runBenchmarkInBackground(String benchmarkId, String inputPath, String outputPath, Long maxBytes,
                                          boolean runSpark, Instant capturedAt) {
        BenchmarkResponse.SingleMachineResult singleMachine = runSingleMachine(inputPath, maxBytes);
        BenchmarkResponse.DistributedResult distributed = runSpark
                ? runDistributed(inputPath, outputPath)
                : null;

        Double speedup = null;
        if (distributed != null && distributed.getDurationMs() > 0 && singleMachine.getDurationMs() > 0) {
            speedup = (double) singleMachine.getDurationMs() / (double) distributed.getDurationMs();
        }

        long fileSize = singleMachine.getLineCount() > 0 ? -1 : 0;
        String status = distributed != null ? distributed.getStatus()
                : singleMachine.getErrorMessage() == null ? "SUCCESS" : "FAILED";
        BenchmarkResponse completed = new BenchmarkResponse(benchmarkId, status, inputPath, fileSize, fileSize,
                singleMachine, distributed, speedup, capturedAt);
        persistBenchmark(completed);
    }

    private void persistBenchmark(BenchmarkResponse response) {
        HBaseMetadataService metadataService = metadataServiceProvider.getIfAvailable();
        if (metadataService == null || !metadataService.isEnabled()) {
            return;
        }
        BenchmarkResponse.DistributedResult distributed = response.getDistributed();
        String status = response.getStatus() != null ? response.getStatus()
                : distributed != null ? distributed.getStatus()
                : response.getSingleMachine().getErrorMessage() == null ? "SUCCESS" : "FAILED";
        BenchmarkSnapshot snapshot = new BenchmarkSnapshot(
                response.getBenchmarkId(),
                response.getInputPath(),
                distributed != null ? distributed.getOutputPath() : null,
                status,
                response.getFileSizeBytes(),
                response.getAnalyzedBytes(),
                response.getSingleMachine().getDurationMs(),
                response.getSingleMachine().getLineCount(),
                response.getSingleMachine().getLevelCounts(),
                response.getSingleMachine().getErrorMessage(),
                distributed != null ? distributed.getJobId() : null,
                distributed != null ? distributed.getYarnAppId() : null,
                distributed != null ? distributed.getDurationMs() : 0L,
                distributed != null ? distributed.getStatus() : null,
                distributed != null ? distributed.getErrorMessage() : null,
                response.getSpeedup(),
                response.getCapturedAt());
        try {
            metadataService.saveBenchmarkResult(snapshot);
        } catch (RuntimeException exception) {
            LOG.warn("Failed to persist benchmark result for {}: {}", response.getInputPath(), exception.getMessage());
        }
    }

    @PreDestroy
    public void shutdown() {
        executorService.shutdownNow();
    }

    private SparkJobResponse waitForCompletion(SparkJobService service, String jobId) {
        long deadline = System.currentTimeMillis() + pollTimeoutMs;
        SparkJobResponse latest = service.getJob(jobId);
        while (latest.getStatus() == SparkJobStatus.PENDING || latest.getStatus() == SparkJobStatus.RUNNING) {
            if (System.currentTimeMillis() > deadline) {
                LOG.warn("Spark job {} did not complete within timeout", jobId);
                break;
            }
            try {
                Thread.sleep(pollIntervalMs);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
            latest = service.getJob(jobId);
        }
        return latest;
    }
}
