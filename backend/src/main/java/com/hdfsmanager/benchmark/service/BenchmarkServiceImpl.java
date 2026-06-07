package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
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
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class BenchmarkServiceImpl implements BenchmarkService {

    private static final Logger LOG = LoggerFactory.getLogger(BenchmarkServiceImpl.class);
    private static final long DEFAULT_POLL_INTERVAL_MS = 3000L;
    private static final long DEFAULT_POLL_TIMEOUT_MS = 10L * 60L * 1000L;
    private static final long DEFAULT_SAMPLE_BYTES = 1L * 1024L * 1024L;
    private static final long MAX_SAMPLE_BYTES = 1L * 1024L * 1024L;
    private static final long HISTORY_QUERY_TIMEOUT_MS = 3000L;
    private static final String BENCHMARK_OUTPUT_BASE_DIR = "/course/spark-output/benchmark";
    private static final DateTimeFormatter OUTPUT_SUFFIX_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
            .withZone(ZoneOffset.UTC);

    private final LogAnalysisService logAnalysisService;
    private final HdfsFileSystemProvider fileSystemProvider;
    private final ObjectProvider<SparkJobService> sparkJobServiceProvider;
    private final ObjectProvider<HBaseMetadataService> metadataServiceProvider;
    private final ExecutorService executorService;
    private final long pollIntervalMs;
    private final long pollTimeoutMs;
    private final Map<String, BenchmarkResponse> benchmarks = new ConcurrentHashMap<>();

    @Autowired
    public BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                                HdfsFileSystemProvider fileSystemProvider,
                                ObjectProvider<SparkJobService> sparkJobServiceProvider,
                                ObjectProvider<HBaseMetadataService> metadataServiceProvider) {
        this(logAnalysisService, fileSystemProvider, sparkJobServiceProvider, metadataServiceProvider,
                Executors.newFixedThreadPool(2));
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         HdfsFileSystemProvider fileSystemProvider,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService) {
        this(logAnalysisService, fileSystemProvider, sparkJobServiceProvider, metadataServiceProvider, executorService,
                DEFAULT_POLL_INTERVAL_MS, DEFAULT_POLL_TIMEOUT_MS);
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider) {
        this(logAnalysisService, null, sparkJobServiceProvider, metadataServiceProvider, Executors.newFixedThreadPool(2));
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService) {
        this(logAnalysisService, null, sparkJobServiceProvider, metadataServiceProvider, executorService,
                DEFAULT_POLL_INTERVAL_MS, DEFAULT_POLL_TIMEOUT_MS);
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService,
                         long pollIntervalMs,
                         long pollTimeoutMs) {
        this(logAnalysisService, null, sparkJobServiceProvider, metadataServiceProvider, executorService,
                pollIntervalMs, pollTimeoutMs);
    }

    BenchmarkServiceImpl(LogAnalysisService logAnalysisService,
                         HdfsFileSystemProvider fileSystemProvider,
                         ObjectProvider<SparkJobService> sparkJobServiceProvider,
                         ObjectProvider<HBaseMetadataService> metadataServiceProvider,
                         ExecutorService executorService,
                         long pollIntervalMs,
                         long pollTimeoutMs) {
        this.logAnalysisService = logAnalysisService;
        this.fileSystemProvider = fileSystemProvider;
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
        long safeMaxBytes = normalizeSampleBytes(request.getMaxBytes());
        updateBenchmark(response);
        executorService.submit(() -> runBenchmarkInBackground(benchmarkId, inputPath, outputPath, safeMaxBytes,
                request.getRunSpark() == null || request.getRunSpark(), capturedAt));
        return response;
    }

    @Override
    public BenchmarkResponse getBenchmark(String benchmarkId) {
        if (benchmarkId == null || benchmarkId.trim().isEmpty()) {
            throw new HdfsOperationException("Benchmark id must not be empty");
        }
        BenchmarkResponse response = benchmarks.get(benchmarkId);
        if (response == null) {
            throw new HdfsOperationException("Benchmark does not exist: " + benchmarkId);
        }
        return response;
    }

    @Override
    public List<MetadataHistoryEntry> queryBenchmarkHistory(String path, int limit) {
        HBaseMetadataService metadataService = metadataServiceProvider.getIfAvailable();
        if (metadataService == null || !metadataService.isEnabled()) {
            return Collections.emptyList();
        }
        CompletableFuture<List<MetadataHistoryEntry>> query = CompletableFuture.supplyAsync(
                () -> metadataService.queryBenchmarkHistory(path, limit));
        try {
            return normalizeTimedOutRunningHistory(query.get(HISTORY_QUERY_TIMEOUT_MS, TimeUnit.MILLISECONDS));
        } catch (TimeoutException exception) {
            query.cancel(true);
            LOG.warn("Benchmark history query timed out after {} ms; returning empty history. Check HBase availability/configuration.",
                    HISTORY_QUERY_TIMEOUT_MS);
            return Collections.emptyList();
        } catch (ExecutionException exception) {
            LOG.warn("Benchmark history query failed; returning empty history: {}", exception.getCause().getMessage());
            return Collections.emptyList();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Benchmark history query interrupted; returning empty history");
            return Collections.emptyList();
        }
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
        LOG.info("Benchmark single-machine stage started: path={}, maxBytes={}", inputPath, maxBytes);
        try {
            LogLevelAnalysisResponse response = logAnalysisService.analyzeLevels(inputPath, maxBytes, "tail", false);
            long durationMs = System.currentTimeMillis() - startedAt;
            LOG.info("Benchmark single-machine stage completed: path={}, analyzedBytes={}, durationMs={}",
                    inputPath, response.getAnalyzedBytes(), durationMs);
            Map<String, Long> levelCounts = new LinkedHashMap<>();
            long total = 0L;
            for (LogLevelStatResponse stat : response.getLevels()) {
                levelCounts.put(stat.getLevel(), stat.getCount());
                total += stat.getCount();
            }
            return new BenchmarkResponse.SingleMachineResult(durationMs, total, levelCounts, null);
        } catch (RuntimeException exception) {
            long durationMs = System.currentTimeMillis() - startedAt;
            LOG.warn("Benchmark single-machine stage failed: path={}, durationMs={}, error={}",
                    inputPath, durationMs, exception.getMessage());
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

    private BenchmarkResponse.DistributedResult runDistributed(String benchmarkId, String inputPath, String sparkInputPath,
                                                               String outputPath,
                                                               BenchmarkSample sample, Instant capturedAt) {
        SparkJobService sparkJobService = sparkJobServiceProvider.getIfAvailable();
        if (sparkJobService == null || !sparkJobService.isEnabled()) {
            return new BenchmarkResponse.DistributedResult(null, null, null, 0L, "DISABLED",
                    "Spark service is disabled");
        }
        SparkJobRequest sparkRequest = new SparkJobRequest();
        sparkRequest.setInputPath(sparkInputPath);
        sparkRequest.setOutputPath(outputPath);
        // 性能对比的Spark作业不应保存到日志分析历史记录表
        sparkRequest.setWriteToHBase(Boolean.FALSE);
        // 标记为内部作业，不在日志分析的作业列表中显示
        sparkRequest.setInternal(Boolean.TRUE);
        if (sample.analyzedBytes > 0) {
            sparkRequest.setMaxBytes(sample.analyzedBytes);
        }

        SparkJobResponse submitted;
        try {
            submitted = sparkJobService.submitLogLevelJob(sparkRequest);
        } catch (RuntimeException exception) {
            return new BenchmarkResponse.DistributedResult(null, null, outputPath, 0L, "FAILED",
                    exception.getMessage());
        }

        BenchmarkResponse.DistributedResult running = toDistributedResult(submitted);
        updateBenchmark(mergeBenchmark(benchmarkId, "RUNNING", inputPath,
                sample.fileSizeBytes, sample.analyzedBytes, null, running, capturedAt));

        SparkJobResponse latest = waitForCompletion(sparkJobService, submitted.getJobId());
        if (latest.getStatus() == SparkJobStatus.PENDING || latest.getStatus() == SparkJobStatus.RUNNING) {
            String message = "Spark job did not complete within " + (pollTimeoutMs / 1000) + " seconds";
            SparkJobResponse cancelled = cancelTimedOutSparkJob(sparkJobService, latest.getJobId());
            String yarnAppId = cancelled != null && cancelled.getYarnAppId() != null
                    ? cancelled.getYarnAppId() : latest.getYarnAppId();
            long durationMs = cancelled != null && cancelled.getDurationMs() > 0
                    ? cancelled.getDurationMs() : latest.getElapsedMs();
            String detail = cancelled != null && cancelled.getDiagnosticMessage() != null
                    ? message + "; " + cancelled.getDiagnosticMessage() : message;
            return new BenchmarkResponse.DistributedResult(latest.getJobId(), yarnAppId,
                    latest.getOutputPath(), durationMs, "TIMEOUT", detail);
        }
        return toDistributedResult(latest);
    }

    private BenchmarkResponse.DistributedResult toDistributedResult(SparkJobResponse response) {
        String message = response.getErrorMessage() != null ? response.getErrorMessage() : response.getDiagnosticMessage();
        long durationMs = response.getDurationMs() > 0 ? response.getDurationMs() : response.getElapsedMs();
        return new BenchmarkResponse.DistributedResult(response.getJobId(), response.getYarnAppId(),
                response.getOutputPath(), durationMs, response.getStatus().name(), message);
    }

    private SparkJobResponse cancelTimedOutSparkJob(SparkJobService service, String jobId) {
        try {
            return service.cancelJob(jobId);
        } catch (RuntimeException exception) {
            LOG.warn("Failed to cancel timed out Spark job {}: {}", jobId, exception.getMessage());
            return null;
        }
    }

    private void runBenchmarkInBackground(String benchmarkId, String inputPath, String outputPath, Long maxBytes,
                                          boolean runSpark, Instant capturedAt) {
        CompletableFuture<BenchmarkResponse.SingleMachineResult> singleFuture = CompletableFuture.supplyAsync(
                () -> runSingleMachine(inputPath, maxBytes));
        CompletableFuture<DistributedBenchmarkResult> distributedFuture = runSpark
                ? CompletableFuture.supplyAsync(() -> runDistributedBranch(benchmarkId, inputPath, outputPath, maxBytes,
                capturedAt))
                : CompletableFuture.completedFuture(new DistributedBenchmarkResult(null, null));

        BenchmarkResponse.SingleMachineResult singleMachine = waitForSingleMachine(singleFuture);
        updateBenchmark(mergeBenchmark(benchmarkId, "RUNNING", inputPath, 0L, 0L, singleMachine, null, capturedAt));

        DistributedBenchmarkResult distributedResult = waitForDistributed(distributedFuture, outputPath);
        BenchmarkResponse.DistributedResult distributed = distributedResult.distributed;
        BenchmarkSample sample = distributedResult.sample;

        Double speedup = null;
        if (distributed != null && distributed.getDurationMs() > 0 && singleMachine.getDurationMs() > 0) {
            speedup = (double) singleMachine.getDurationMs() / (double) distributed.getDurationMs();
        }

        long fileSize = sample != null ? sample.fileSizeBytes : singleMachine.getLineCount() > 0 ? -1 : 0;
        long analyzedBytes = sample != null ? sample.analyzedBytes : fileSize;
        String status = distributed != null ? distributed.getStatus()
                : singleMachine.getErrorMessage() == null ? "SUCCESS" : "FAILED";
        BenchmarkResponse completed = new BenchmarkResponse(benchmarkId, status, inputPath, fileSize, analyzedBytes,
                singleMachine, distributed, speedup, capturedAt);
        updateBenchmark(completed);
    }

    private DistributedBenchmarkResult runDistributedBranch(String benchmarkId, String inputPath, String outputPath,
                                                           Long maxBytes, Instant capturedAt) {
        BenchmarkSample sample = null;
        try {
            sample = resolveSparkInput(inputPath, maxBytes);
            BenchmarkResponse.DistributedResult distributed = runDistributed(benchmarkId, inputPath, sample.path,
                    outputPath, sample, capturedAt);
            updateBenchmark(mergeBenchmark(benchmarkId, "RUNNING", inputPath, sample.fileSizeBytes,
                    sample.analyzedBytes, null, distributed, capturedAt));
            return new DistributedBenchmarkResult(distributed, sample);
        } catch (RuntimeException exception) {
            BenchmarkResponse.DistributedResult distributed = new BenchmarkResponse.DistributedResult(null, null,
                    outputPath, 0L, "FAILED", exception.getMessage());
            return new DistributedBenchmarkResult(distributed, sample);
        }
    }

    private BenchmarkResponse.SingleMachineResult waitForSingleMachine(
            CompletableFuture<BenchmarkResponse.SingleMachineResult> future) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new BenchmarkResponse.SingleMachineResult(0L, 0L, new LinkedHashMap<>(),
                    "Single-machine benchmark interrupted");
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            return new BenchmarkResponse.SingleMachineResult(0L, 0L, new LinkedHashMap<>(), cause.getMessage());
        }
    }

    private DistributedBenchmarkResult waitForDistributed(CompletableFuture<DistributedBenchmarkResult> future,
                                                         String outputPath) {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return new DistributedBenchmarkResult(new BenchmarkResponse.DistributedResult(null, null, outputPath, 0L,
                    "FAILED", "Spark benchmark interrupted"), null);
        } catch (ExecutionException exception) {
            Throwable cause = exception.getCause() != null ? exception.getCause() : exception;
            return new DistributedBenchmarkResult(new BenchmarkResponse.DistributedResult(null, null, outputPath, 0L,
                    "FAILED", cause.getMessage()), null);
        }
    }

    private BenchmarkResponse mergeBenchmark(String benchmarkId, String status, String inputPath, long fileSizeBytes,
                                             long analyzedBytes,
                                             BenchmarkResponse.SingleMachineResult singleMachine,
                                             BenchmarkResponse.DistributedResult distributed,
                                             Instant capturedAt) {
        BenchmarkResponse current = benchmarks.get(benchmarkId);
        BenchmarkResponse.SingleMachineResult mergedSingle = singleMachine != null ? singleMachine
                : current != null ? current.getSingleMachine()
                : new BenchmarkResponse.SingleMachineResult(0L, 0L, new LinkedHashMap<>(), null);
        BenchmarkResponse.DistributedResult mergedDistributed = distributed != null ? distributed
                : current != null ? current.getDistributed()
                : new BenchmarkResponse.DistributedResult(null, null, null, 0L, "RUNNING", null);
        long mergedFileSize = fileSizeBytes > 0 ? fileSizeBytes : current != null ? current.getFileSizeBytes() : 0L;
        long mergedAnalyzedBytes = analyzedBytes > 0 ? analyzedBytes : current != null ? current.getAnalyzedBytes() : 0L;
        return new BenchmarkResponse(benchmarkId, status, inputPath, mergedFileSize, mergedAnalyzedBytes,
                mergedSingle, mergedDistributed, current != null ? current.getSpeedup() : null, capturedAt);
    }

    private BenchmarkSample resolveSparkInput(String inputPath, Long maxBytes) {
        LOG.info("Benchmark Spark input resolved without local sampling: path={}, maxBytes={}", inputPath, maxBytes);
        if (fileSystemProvider == null) {
            return new BenchmarkSample(inputPath, -1L, -1L, false);
        }
        try (FileSystem fileSystem = fileSystemProvider.createFileSystem()) {
            Path sourcePath = new Path(inputPath);
            if (!fileSystem.exists(sourcePath)) {
                throw new HdfsOperationException("Benchmark input path does not exist: " + inputPath);
            }
            FileStatus status = fileSystem.getFileStatus(sourcePath);
            if (!status.isFile()) {
                throw new HdfsOperationException("Benchmark input path is not a file: " + inputPath);
            }
            long analyzedBytes = Math.min(status.getLen(), normalizeSampleBytes(maxBytes));
            LOG.info("Benchmark Spark input uses original HDFS file: path={}, fileSizeBytes={}, analyzedBytes={}",
                    inputPath, status.getLen(), analyzedBytes);
            return new BenchmarkSample(inputPath, status.getLen(), analyzedBytes, false);
        } catch (IOException exception) {
            throw new HdfsOperationException("Failed to inspect benchmark Spark input: " + inputPath, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HdfsOperationException("Interrupted while inspecting benchmark Spark input: " + inputPath, exception);
        }
    }

    private BenchmarkSample createBenchmarkSample(String inputPath, String outputPath, Long maxBytes) {
        long limit = normalizeSampleBytes(maxBytes);
        LOG.info("Benchmark Spark sample creation started: path={}, maxBytes={}, limitBytes={}",
                inputPath, maxBytes, limit);
        if (fileSystemProvider == null) {
            LOG.info("Benchmark Spark sample creation skipped: no HDFS provider, path={}, analyzedBytes={}", inputPath, limit);
            return new BenchmarkSample(inputPath, -1L, limit, false);
        }
        long startedAt = System.currentTimeMillis();
        String samplePath = outputPath + ".sample";
        try (FileSystem fileSystem = fileSystemProvider.createFileSystem()) {
            Path sourcePath = new Path(inputPath);
            if (!fileSystem.exists(sourcePath)) {
                throw new HdfsOperationException("Benchmark input path does not exist: " + inputPath);
            }
            FileStatus status = fileSystem.getFileStatus(sourcePath);
            if (!status.isFile()) {
                throw new HdfsOperationException("Benchmark input path is not a file: " + inputPath);
            }

            long startOffset = Math.max(0L, status.getLen() - limit);
            long analyzedBytes = status.getLen() - startOffset;
            Path targetPath = new Path(samplePath);
            ensureParentDirectory(fileSystem, targetPath);
            if (fileSystem.exists(targetPath)) {
                fileSystem.delete(targetPath, true);
            }
            try (FSDataInputStream inputStream = fileSystem.open(sourcePath);
                 FSDataOutputStream outputStream = fileSystem.create(targetPath, true);
                 BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8))) {
                inputStream.seek(startOffset);
                if (startOffset > 0) {
                    reader.readLine();
                }
                String line;
                while ((line = reader.readLine()) != null) {
                    writer.write(line);
                    writer.write('\n');
                }
            }
            LOG.info("Benchmark Spark sample creation completed: sourcePath={}, samplePath={}, fileSizeBytes={}, analyzedBytes={}, durationMs={}",
                    inputPath, samplePath, status.getLen(), analyzedBytes, System.currentTimeMillis() - startedAt);
            return new BenchmarkSample(samplePath, status.getLen(), analyzedBytes, true);
        } catch (IOException exception) {
            LOG.warn("Benchmark Spark sample creation failed: path={}, durationMs={}, error={}",
                    inputPath, System.currentTimeMillis() - startedAt, exception.getMessage());
            throw new HdfsOperationException("Failed to create benchmark Spark sample: " + inputPath, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Benchmark Spark sample creation interrupted: path={}, durationMs={}",
                    inputPath, System.currentTimeMillis() - startedAt);
            throw new HdfsOperationException("Interrupted while creating benchmark Spark sample: " + inputPath, exception);
        }
    }

    private void ensureParentDirectory(FileSystem fileSystem, Path path) throws IOException {
        Path parent = path.getParent();
        if (parent != null && !fileSystem.exists(parent) && !fileSystem.mkdirs(parent)) {
            throw new IOException("Failed to create HDFS benchmark output directory: " + parent);
        }
    }

    private long normalizeSampleBytes(Long maxBytes) {
        if (maxBytes == null) {
            return DEFAULT_SAMPLE_BYTES;
        }
        if (maxBytes <= 0) {
            throw new HdfsOperationException("maxBytes must be greater than 0");
        }
        return Math.min(maxBytes, MAX_SAMPLE_BYTES);
    }

    private void cleanupBenchmarkSample(BenchmarkSample sample) {
        if (sample == null || !sample.temporary || fileSystemProvider == null) {
            return;
        }
        try (FileSystem fileSystem = fileSystemProvider.createFileSystem()) {
            Path path = new Path(sample.path);
            if (fileSystem.exists(path)) {
                fileSystem.delete(path, false);
            }
        } catch (IOException | InterruptedException exception) {
            LOG.warn("Failed to clean benchmark sample {}: {}", sample.path, exception.getMessage());
            if (exception instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void updateBenchmark(BenchmarkResponse response) {
        benchmarks.put(response.getBenchmarkId(), response);
        persistBenchmark(response);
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

    private static final class DistributedBenchmarkResult {
        private final BenchmarkResponse.DistributedResult distributed;
        private final BenchmarkSample sample;

        private DistributedBenchmarkResult(BenchmarkResponse.DistributedResult distributed, BenchmarkSample sample) {
            this.distributed = distributed;
            this.sample = sample;
        }
    }

    private static final class BenchmarkSample {
        private final String path;
        private final long fileSizeBytes;
        private final long analyzedBytes;
        private final boolean temporary;

        private BenchmarkSample(String path, long fileSizeBytes, long analyzedBytes, boolean temporary) {
            this.path = path;
            this.fileSizeBytes = fileSizeBytes;
            this.analyzedBytes = analyzedBytes;
            this.temporary = temporary;
        }
    }
}
