package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelStatResponse;
import com.hdfsmanager.loganalysis.service.LogAnalysisService;
import com.hdfsmanager.metadata.dto.BenchmarkSnapshot;
import com.hdfsmanager.metadata.dto.LogLevelSnapshot;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;
import com.hdfsmanager.metadata.service.HBaseMetadataService;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkJobStatus;
import com.hdfsmanager.spark.dto.SparkLogLevelResultResponse;
import com.hdfsmanager.spark.service.SparkJobService;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FSInputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BenchmarkServiceImplTest {

    @Test
    void submitBenchmarkPersistsRunningImmediatelyAndExecutesWorkInBackground() {
        CountingLogAnalysisService logAnalysisService = new CountingLogAnalysisService();
        CapturingSparkJobService sparkJobService = new CapturingSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);
        CapturingMetadataService metadataService = new CapturingMetadataService();
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(metadataService);
        ManualExecutorService executorService = new ManualExecutorService();

        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider,
                metadataServiceProvider, executorService);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setRunSpark(true);

        BenchmarkResponse submitted = service.runLogLevelBenchmark(request);

        assertThat(submitted.getBenchmarkId()).isNotBlank();
        assertThat(submitted.getStatus()).isEqualTo("RUNNING");
        assertThat(submitted.getDistributed()).isNotNull();
        assertThat(submitted.getDistributed().getOutputPath())
                .startsWith("/course/spark-output/benchmark/Zookeeper-");
        assertThat(logAnalysisService.calls.get()).isZero();
        assertThat(sparkJobService.submittedRequest.get()).isNull();
        assertThat(metadataService.savedBenchmarks).hasSize(1);
        assertThat(metadataService.savedBenchmarks.get(0).getBenchmarkId()).isEqualTo(submitted.getBenchmarkId());
        assertThat(metadataService.savedBenchmarks.get(0).getStatus()).isEqualTo("RUNNING");

        executorService.runNext();

        assertThat(logAnalysisService.calls.get()).isEqualTo(1);
        assertThat(sparkJobService.submittedRequest.get()).isNotNull();
        assertThat(metadataService.savedBenchmarks).hasSize(4);
        assertThat(metadataService.savedBenchmarks.get(2).getBenchmarkId()).isEqualTo(submitted.getBenchmarkId());
        assertThat(metadataService.savedBenchmarks.get(2).getStatus()).isEqualTo("RUNNING");
        assertThat(metadataService.savedBenchmarks.get(2).getSparkJobId()).isEqualTo("job-1");
        assertThat(metadataService.savedBenchmarks.get(3).getBenchmarkId()).isEqualTo(submitted.getBenchmarkId());
        assertThat(metadataService.savedBenchmarks.get(3).getStatus()).isEqualTo("SUCCESS");
        assertThat(metadataService.savedBenchmarks.get(3).getCapturedAt()).isEqualTo(submitted.getCapturedAt());
    }

    @Test
    void benchmarkGeneratesOutputPathUnderFixedBenchmarkDirectory() {
        LogAnalysisService logAnalysisService = mock(LogAnalysisService.class);
        when(logAnalysisService.analyzeLevels(eq("/course/logs/Zookeeper.log"), any(), eq("tail")))
                .thenReturn(logResponse());

        CapturingSparkJobService sparkJobService = new CapturingSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(null);

        ManualExecutorService executorService = new ManualExecutorService();
        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider,
                metadataServiceProvider, executorService);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setRunSpark(true);

        BenchmarkResponse response = service.runLogLevelBenchmark(request);

        assertThat(response.getDistributed()).isNotNull();
        assertThat(response.getDistributed().getStatus()).isEqualTo("RUNNING");
        assertThat(response.getDistributed().getOutputPath())
                .startsWith("/course/spark-output/benchmark/Zookeeper-");
        assertThat(sparkJobService.submittedRequest.get()).isNull();

        executorService.runNext();

        assertThat(sparkJobService.submittedRequest.get()).isNotNull();
        assertThat(sparkJobService.submittedRequest.get().getOutputPath())
                .isEqualTo(response.getDistributed().getOutputPath());
        assertThat(sparkJobService.submittedRequest.get().getOutputPath())
                .isNotEqualTo("/user/should-not-be-used");
    }

    @Test
    void benchmarkCreatesSampleParentDirectoryBeforeSubmittingSpark() throws Exception {
        LogAnalysisService logAnalysisService = mock(LogAnalysisService.class);
        when(logAnalysisService.analyzeLevels(eq("/course/logs/HDFS.log"), any(), eq("tail")))
                .thenReturn(logResponse());
        CapturingSparkJobService sparkJobService = new CapturingSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(null);
        HdfsFileSystemProvider fileSystemProvider = mock(HdfsFileSystemProvider.class);
        FileSystem fileSystem = mock(FileSystem.class);
        Path inputPath = new Path("/course/logs/HDFS.log");
        byte[] content = "INFO start\nERROR failed\n".getBytes();
        ByteArrayOutputStream sampleContent = new ByteArrayOutputStream();

        when(fileSystemProvider.createFileSystem()).thenReturn(fileSystem);
        when(fileSystem.exists(any(Path.class))).thenAnswer(invocation -> inputPath.equals(invocation.getArgument(0)));
        when(fileSystem.getFileStatus(inputPath)).thenReturn(new FileStatus(content.length, false, 1, 1024, 0, inputPath));
        when(fileSystem.open(inputPath)).thenReturn(new FSDataInputStream(new ByteArrayFsInputStream(content)));
        when(fileSystem.mkdirs(new Path("/course/spark-output/benchmark"))).thenReturn(true);
        when(fileSystem.create(any(Path.class), eq(true))).thenReturn(new FSDataOutputStream(sampleContent, null));

        ManualExecutorService executorService = new ManualExecutorService();
        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, fileSystemProvider,
                sparkJobServiceProvider, metadataServiceProvider, executorService);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/HDFS.log");
        request.setRunSpark(true);

        BenchmarkResponse response = service.runLogLevelBenchmark(request);
        executorService.runNext();

        verify(fileSystem).mkdirs(new Path("/course/spark-output/benchmark"));
        assertThat(sampleContent.toString()).isEqualTo("INFO start\nERROR failed\n");
        assertThat(sparkJobService.submittedRequest.get().getInputPath())
                .isEqualTo(response.getDistributed().getOutputPath() + ".sample");
        assertThat(sparkJobService.submittedRequest.get().getOutputPath())
                .isEqualTo(response.getDistributed().getOutputPath());
    }

    @Test
    void savesBenchmarkResultToHBaseMetadataWhenAvailable() {
        LogAnalysisService logAnalysisService = mock(LogAnalysisService.class);
        when(logAnalysisService.analyzeLevels(eq("/course/logs/Zookeeper.log"), any(), eq("tail")))
                .thenReturn(logResponse());

        CapturingSparkJobService sparkJobService = new CapturingSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);
        CapturingMetadataService metadataService = new CapturingMetadataService();
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(metadataService);

        ManualExecutorService executorService = new ManualExecutorService();
        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider,
                metadataServiceProvider, executorService);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setRunSpark(true);

        BenchmarkResponse response = service.runLogLevelBenchmark(request);
        executorService.runNext();

        BenchmarkSnapshot snapshot = metadataService.savedBenchmark.get();
        assertThat(snapshot).isNotNull();
        assertThat(snapshot.getBenchmarkId()).isEqualTo(response.getBenchmarkId());
        assertThat(snapshot.getInputPath()).isEqualTo("/course/logs/Zookeeper.log");
        assertThat(snapshot.getOutputPath()).isEqualTo(response.getDistributed().getOutputPath());
        assertThat(snapshot.getStatus()).isEqualTo("SUCCESS");
        assertThat(snapshot.getSingleMachineDurationMs()).isGreaterThanOrEqualTo(0L);
        assertThat(snapshot.getSingleMachineLineCount()).isEqualTo(3L);
        assertThat(snapshot.getSingleMachineLevelCounts()).containsEntry("INFO", 2L).containsEntry("ERROR", 1L);
        assertThat(snapshot.getSparkJobId()).isEqualTo("job-1");
        assertThat(snapshot.getSparkYarnAppId()).isEqualTo("application_1_1");
        assertThat(snapshot.getSparkDurationMs()).isEqualTo(10L);
        assertThat(snapshot.getSparkStatus()).isEqualTo("SUCCESS");
    }

    @Test
    void marksBenchmarkTimeoutWhenSparkNeverCompletes() {
        CountingLogAnalysisService logAnalysisService = new CountingLogAnalysisService();
        AlwaysRunningSparkJobService sparkJobService = new AlwaysRunningSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);
        CapturingMetadataService metadataService = new CapturingMetadataService();
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(metadataService);
        ManualExecutorService executorService = new ManualExecutorService();

        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider,
                metadataServiceProvider, executorService, 1L, 1L);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/HDFS-2026.log");
        request.setRunSpark(true);

        BenchmarkResponse submitted = service.runLogLevelBenchmark(request);
        executorService.runNext();

        BenchmarkSnapshot snapshot = metadataService.savedBenchmark.get();
        assertThat(snapshot.getBenchmarkId()).isEqualTo(submitted.getBenchmarkId());
        assertThat(snapshot.getStatus()).isEqualTo("TIMEOUT");
        assertThat(snapshot.getSparkStatus()).isEqualTo("TIMEOUT");
        assertThat(snapshot.getSparkErrorMessage()).contains("did not complete within");
        assertThat(sparkJobService.cancelledJobId.get()).isEqualTo("job-running");
    }

    @Test
    void queriesBenchmarkHistoryFromHBaseMetadataWhenAvailable() {
        LogAnalysisService logAnalysisService = mock(LogAnalysisService.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        CapturingMetadataService metadataService = new CapturingMetadataService();
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("benchmarkId", "benchmark-1");
        fields.put("status", "SUCCESS");
        metadataService.history = Collections.singletonList(new MetadataHistoryEntry("row-1",
                "/course/logs/Zookeeper.log", Instant.parse("2026-06-04T08:00:00Z"), fields));
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        when(metadataServiceProvider.getIfAvailable()).thenReturn(metadataService);

        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider,
                metadataServiceProvider);

        List<MetadataHistoryEntry> history = service.queryBenchmarkHistory("/course/logs/Zookeeper.log", 10);

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getFields()).containsEntry("benchmarkId", "benchmark-1");
        assertThat(metadataService.queriedPath).isEqualTo("/course/logs/Zookeeper.log");
        assertThat(metadataService.queriedLimit).isEqualTo(10);
    }

    private static LogLevelAnalysisResponse logResponse() {
        return new LogLevelAnalysisResponse("/course/logs/Zookeeper.log", 100L, "tail", 0L, 100L, 100L,
                List.of(new LogLevelStatResponse("INFO", 2L),
                        new LogLevelStatResponse("ERROR", 1L)), false);
    }

    private static final class CountingLogAnalysisService implements LogAnalysisService {

        private final AtomicInteger calls = new AtomicInteger();

        @Override
        public LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample) {
            calls.incrementAndGet();
            return logResponse();
        }

        @Override
        public LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample, boolean persistToHBase) {
            calls.incrementAndGet();
            return logResponse();
        }
    }

    private static final class ManualExecutorService extends AbstractExecutorService {

        private final List<Runnable> tasks = new ArrayList<>();
        private boolean shutdown;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            List<Runnable> pending = new ArrayList<>(tasks);
            tasks.clear();
            return pending;
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown && tasks.isEmpty();
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return isTerminated();
        }

        @Override
        public void execute(Runnable command) {
            tasks.add(command);
        }

        private void runNext() {
            tasks.remove(0).run();
        }
    }

    private static final class AlwaysRunningSparkJobService implements SparkJobService {

        private final AtomicReference<String> cancelledJobId = new AtomicReference<>();

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public SparkJobResponse submitLogLevelJob(SparkJobRequest request) {
            Instant now = Instant.now();
            return new SparkJobResponse("job-running", "application_running", SparkJobStatus.RUNNING,
                    request.getInputPath(), request.getOutputPath(), now, now, null, 0L, null, null, null);
        }

        @Override
        public SparkJobResponse getJob(String jobId) {
            Instant now = Instant.now();
            return new SparkJobResponse(jobId, "application_running", SparkJobStatus.RUNNING,
                    "/course/logs/HDFS-2026.log", "/course/spark-output/benchmark/HDFS-2026-20260604-141845",
                    now, now, null, 0L, null, null, null);
        }

        @Override
        public SparkJobResponse cancelJob(String jobId) {
            cancelledJobId.set(jobId);
            Instant now = Instant.now();
            return new SparkJobResponse(jobId, "application_running", SparkJobStatus.CANCELLED,
                    "/course/logs/HDFS-2026.log", "/course/spark-output/benchmark/HDFS-2026-20260604-141845",
                    now, now, now, 1L, null, null, "Spark job cancellation requested");
        }

        @Override
        public SparkLogLevelResultResponse getLogLevelResult(String jobId) {
            return new SparkLogLevelResultResponse();
        }

        @Override
        public List<SparkJobResponse> listJobs() {
            return Collections.emptyList();
        }
    }

    private static final class CapturingSparkJobService implements SparkJobService {

        private final AtomicReference<SparkJobRequest> submittedRequest = new AtomicReference<>();

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public SparkJobResponse submitLogLevelJob(SparkJobRequest request) {
            submittedRequest.set(request);
            return response(SparkJobStatus.SUCCESS);
        }

        @Override
        public SparkJobResponse getJob(String jobId) {
            return response(SparkJobStatus.SUCCESS);
        }

        @Override
        public SparkJobResponse cancelJob(String jobId) {
            return response(SparkJobStatus.CANCELLED);
        }

        @Override
        public SparkLogLevelResultResponse getLogLevelResult(String jobId) {
            return new SparkLogLevelResultResponse();
        }

        @Override
        public java.util.List<SparkJobResponse> listJobs() {
            return Collections.emptyList();
        }

        private SparkJobResponse response(SparkJobStatus status) {
            Instant now = Instant.now();
            String outputPath = submittedRequest.get() != null
                    ? submittedRequest.get().getOutputPath()
                    : "/course/spark-output/benchmark/Zookeeper-20260604-144700";
            return new SparkJobResponse("job-1", "application_1_1", status, "/course/logs/Zookeeper.log",
                    outputPath, now, now, now, 10L, null, null, null);
        }
    }

    private static class ByteArrayFsInputStream extends FSInputStream {

        private final ByteArrayInputStream delegate;

        ByteArrayFsInputStream(byte[] content) {
            this.delegate = new ByteArrayInputStream(content);
        }

        @Override
        public void seek(long desired) {
            delegate.reset();
            delegate.skip(desired);
        }

        @Override
        public long getPos() {
            return 0;
        }

        @Override
        public boolean seekToNewSource(long targetPos) {
            return false;
        }

        @Override
        public int read() {
            return delegate.read();
        }

        @Override
        public int read(byte[] bytes, int offset, int length) {
            return delegate.read(bytes, offset, length);
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }

    private static final class CapturingMetadataService implements HBaseMetadataService {

        private final AtomicReference<BenchmarkSnapshot> savedBenchmark = new AtomicReference<>();
        private final List<BenchmarkSnapshot> savedBenchmarks = new ArrayList<>();
        private List<MetadataHistoryEntry> history = Collections.emptyList();
        private String queriedPath;
        private int queriedLimit;

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public void saveLogLevelStat(LogLevelSnapshot snapshot) {
        }

        @Override
        public void saveBenchmarkResult(BenchmarkSnapshot snapshot) {
            savedBenchmark.set(snapshot);
            savedBenchmarks.add(snapshot);
        }

        @Override
        public List<MetadataHistoryEntry> queryLogLevelHistory(String path, int limit) {
            return Collections.emptyList();
        }

        @Override
        public List<MetadataHistoryEntry> queryBenchmarkHistory(String path, int limit) {
            queriedPath = path;
            queriedLimit = limit;
            return history;
        }
    }
}
