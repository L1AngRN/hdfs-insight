package com.hdfsmanager.spark.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.config.HBaseProperties;
import com.hdfsmanager.config.SparkProperties;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkJobStatus;
import com.hdfsmanager.spark.dto.SparkLogLevelResultResponse;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import javax.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(prefix = "spark", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SparkJobServiceImpl implements SparkJobService {

    private static final Logger LOG = LoggerFactory.getLogger(SparkJobServiceImpl.class);
    private static final int TAIL_LINES = 80;
    private static final int DEFAULT_BUCKET_MINUTES = 1;
    private static final Pattern APP_ID_PATTERN = Pattern.compile("application_\\d+_\\d+");

    private final SparkProperties sparkProperties;
    private final ObjectProvider<HBaseProperties> hbasePropertiesProvider;
    private final HdfsFileSystemProvider fileSystemProvider;
    private final ExecutorService executorService;
    private final ObjectMapper objectMapper;
    private final Map<String, SparkJobRecord> jobs = new ConcurrentHashMap<>();

    @Autowired
    public SparkJobServiceImpl(SparkProperties sparkProperties,
                               ObjectProvider<HBaseProperties> hbasePropertiesProvider,
                               HdfsFileSystemProvider fileSystemProvider) {
        this(sparkProperties, hbasePropertiesProvider, fileSystemProvider, Executors.newFixedThreadPool(2));
    }

    SparkJobServiceImpl(SparkProperties sparkProperties,
                        ObjectProvider<HBaseProperties> hbasePropertiesProvider,
                        HdfsFileSystemProvider fileSystemProvider,
                        ExecutorService executorService) {
        this.sparkProperties = sparkProperties;
        this.hbasePropertiesProvider = hbasePropertiesProvider;
        this.fileSystemProvider = fileSystemProvider;
        this.executorService = executorService;
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
    }

    @Override
    public boolean isEnabled() {
        return sparkProperties.isEnabled();
    }

    @Override
    public SparkJobResponse submitLogLevelJob(SparkJobRequest request) {
        if (request == null) {
            throw new HdfsOperationException("Spark job request must not be empty");
        }
        String inputPath = requireHdfsPath(request.getInputPath(), "Spark input path must not be empty");
        String outputPath = request.getOutputPath() == null || request.getOutputPath().trim().isEmpty()
                ? generateDefaultOutputPath(inputPath)
                : requireHdfsPath(request.getOutputPath(), "Spark output path must not be empty");
        boolean writeToHBase = request.getWriteToHBase() == null
                ? hbaseAvailable()
                : request.getWriteToHBase() && hbaseAvailable();
        int bucketMinutes = request.getBucketMinutes() == null || request.getBucketMinutes() <= 0
                ? DEFAULT_BUCKET_MINUTES
                : request.getBucketMinutes();

        SparkJobRecord record = new SparkJobRecord(UUID.randomUUID().toString(), inputPath, outputPath, bucketMinutes);
        jobs.put(record.jobId, record);
        executorService.submit(() -> runJob(record, writeToHBase));
        return record.toResponse();
    }

    @Override
    public SparkJobResponse getJob(String jobId) {
        return requireJobRecord(jobId).toResponse();
    }

    @Override
    public SparkLogLevelResultResponse getLogLevelResult(String jobId) {
        SparkJobRecord record = requireJobRecord(jobId);
        if (record.status != SparkJobStatus.SUCCESS) {
            throw new HdfsOperationException("Spark job result is only available after SUCCESS: " + jobId);
        }
        try (FileSystem fileSystem = fileSystemProvider.createFileSystem()) {
            Path resultPath = new Path(record.outputPath);
            if (!fileSystem.exists(resultPath)) {
                throw new HdfsOperationException("Spark job result does not exist on HDFS: " + record.outputPath);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    fileSystem.open(resultPath), StandardCharsets.UTF_8))) {
                return objectMapper.readValue(reader, SparkLogLevelResultResponse.class);
            }
        } catch (IOException exception) {
            throw new HdfsOperationException("Failed to read Spark job result: " + record.outputPath, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HdfsOperationException("Interrupted while reading Spark job result: " + record.outputPath, exception);
        }
    }

    @Override
    public List<SparkJobResponse> listJobs() {
        return jobs.values().stream()
                .sorted(Comparator.comparing((SparkJobRecord r) -> r.submittedAt).reversed())
                .map(SparkJobRecord::toResponse)
                .collect(Collectors.toList());
    }

    @PreDestroy
    public void shutdown() {
        executorService.shutdownNow();
    }

    private void runJob(SparkJobRecord record, boolean writeToHBase) {
        record.status = SparkJobStatus.RUNNING;
        record.startedAt = Instant.now();
        long startedAt = System.currentTimeMillis();
        try {
            ProcessBuilder builder = new ProcessBuilder(buildSubmitCommand(record, writeToHBase));
            builder.redirectErrorStream(true);
            if (!isSshSubmitMode()) {
                builder.environment().put("SPARK_HOME", sparkProperties.getSparkHome());
                builder.environment().put("HADOOP_CONF_DIR", sparkProperties.getHadoopConfDir());
            }

            Process process = builder.start();
            CapturedOutput output = readStream(process.getInputStream());

            int exitCode = process.waitFor();
            record.stdoutTail = output.tail();
            record.stderrTail = null;
            record.yarnAppId = extractApplicationId(output.full());
            record.status = exitCode == 0 ? SparkJobStatus.SUCCESS : SparkJobStatus.FAILED;
            if (exitCode != 0) {
                record.errorMessage = "spark-submit exit code: " + exitCode;
            }
        } catch (IOException exception) {
            record.status = SparkJobStatus.FAILED;
            record.errorMessage = exception.getMessage();
            LOG.warn("Spark job submission failed: {}", exception.getMessage());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            record.status = SparkJobStatus.FAILED;
            record.errorMessage = "Interrupted while waiting for spark-submit";
        } finally {
            record.finishedAt = Instant.now();
            record.durationMs = System.currentTimeMillis() - startedAt;
        }
    }

    private List<String> buildSubmitCommand(SparkJobRecord record, boolean writeToHBase) {
        List<String> sparkCommand = buildSparkSubmitCommand(record, writeToHBase);
        if (isSshSubmitMode()) {
            return buildSshCommand(sparkCommand);
        }
        return sparkCommand;
    }

    List<String> buildSparkSubmitCommand(SparkJobRecord record, boolean writeToHBase) {
        List<String> command = new ArrayList<>();
        command.add(resolveSparkSubmit());
        command.add("--master");
        command.add(sparkProperties.getMaster());
        command.add("--deploy-mode");
        command.add(sparkProperties.getDeployMode());
        command.add("--class");
        command.add(sparkProperties.getLogLevelJobClass());
        command.add("--num-executors");
        command.add(String.valueOf(sparkProperties.getNumExecutors()));
        command.add("--executor-memory");
        command.add(sparkProperties.getExecutorMemory());
        command.add("--executor-cores");
        command.add(String.valueOf(sparkProperties.getExecutorCores()));
        command.add("--driver-memory");
        command.add(sparkProperties.getDriverMemory());
        command.add("--name");
        command.add("HdfsLogLevelAnalysisJob-" + record.jobId);
        command.add(sparkProperties.getJobJar());
        command.add(record.inputPath);
        command.add(record.outputPath);
        command.add("bucket.minutes=" + record.bucketMinutes);
        if (writeToHBase) {
            HBaseProperties hbaseProperties = hbasePropertiesProvider.getIfAvailable();
            if (hbaseProperties != null && hbaseProperties.isEnabled()) {
                command.add("hbase.enabled=true");
                command.add("hbase.zookeeper.quorum=" + hbaseProperties.getZookeeperQuorum());
                command.add("hbase.zookeeper.port=" + hbaseProperties.getZookeeperPort());
                command.add("hbase.zookeeper.znode=" + hbaseProperties.getZookeeperZnode());
                command.add("hbase.namespace=" + hbaseProperties.getNamespace());
            }
        }
        return command;
    }

    private List<String> buildSshCommand(List<String> sparkCommand) {
        SparkProperties.Remote remote = sparkProperties.getRemote();
        validateRemote(remote);

        List<String> command = new ArrayList<>();
        command.add("ssh");
        command.add("-p");
        command.add(String.valueOf(remote.getPort()));
        command.add("-o");
        command.add("BatchMode=yes");
        command.add("-o");
        command.add("ConnectTimeout=" + Math.max(1, remote.getConnectTimeoutMs() / 1000));
        command.add("-o");
        command.add("StrictHostKeyChecking=" + (remote.isStrictHostKeyChecking() ? "yes" : "no"));
        if (remote.getPrivateKeyPath() != null && !remote.getPrivateKeyPath().trim().isEmpty()) {
            command.add("-i");
            command.add(remote.getPrivateKeyPath().trim());
        }
        command.add(remote.getUser().trim() + "@" + remote.getHost().trim());
        command.add(buildRemoteCommand(sparkCommand, remote.getRunAsUser()));
        return command;
    }

    private String buildRemoteCommand(List<String> sparkCommand, String runAsUser) {
        String remoteSparkCommand = sparkCommand.stream()
                .map(this::shellQuote)
                .collect(Collectors.joining(" "));
        String prefix = "export SPARK_HOME=" + shellQuote(sparkProperties.getSparkHome())
                + " HADOOP_CONF_DIR=" + shellQuote(sparkProperties.getHadoopConfDir()) + "; ";
        String command = prefix + remoteSparkCommand;
        if (runAsUser == null || runAsUser.trim().isEmpty()) {
            return command;
        }
        return "sudo -n -u " + shellQuote(runAsUser.trim()) + " bash -lc " + shellQuote(command);
    }

    private void validateRemote(SparkProperties.Remote remote) {
        if (remote == null) {
            throw new HdfsOperationException("Spark SSH remote configuration must not be empty");
        }
        if (remote.getHost() == null || remote.getHost().trim().isEmpty()) {
            throw new HdfsOperationException("Spark SSH remote host must not be empty");
        }
        if (remote.getUser() == null || remote.getUser().trim().isEmpty()) {
            throw new HdfsOperationException("Spark SSH remote user must not be empty");
        }
    }

    private String shellQuote(String value) {
        if (value == null) {
            return "''";
        }
        return "'" + value.replace("'", "'\\''") + "'";
    }

    private String resolveSparkSubmit() {
        String sparkHome = sparkProperties.getSparkHome();
        if (isSshSubmitMode()) {
            return sparkHome.replaceAll("/+$", "") + "/bin/spark-submit";
        }
        String binary = isWindows() ? "spark-submit.cmd" : "spark-submit";
        return new File(sparkHome, "bin" + File.separator + binary).getAbsolutePath();
    }

    private boolean isSshSubmitMode() {
        return "ssh".equalsIgnoreCase(sparkProperties.getSubmitMode());
    }

    private boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private boolean hbaseAvailable() {
        HBaseProperties hbaseProperties = hbasePropertiesProvider.getIfAvailable();
        return hbaseProperties != null && hbaseProperties.isEnabled();
    }

    private SparkJobRecord requireJobRecord(String jobId) {
        if (jobId == null || jobId.trim().isEmpty()) {
            throw new HdfsOperationException("Spark jobId must not be empty");
        }
        SparkJobRecord record = jobs.get(jobId);
        if (record == null) {
            throw new HdfsOperationException("Spark job does not exist: " + jobId);
        }
        return record;
    }

    private String extractApplicationId(String log) {
        if (log == null || log.isEmpty()) {
            return null;
        }
        Matcher matcher = APP_ID_PATTERN.matcher(log);
        String last = null;
        while (matcher.find()) {
            last = matcher.group();
        }
        return last;
    }

    private String generateDefaultOutputPath(String inputPath) {
        String baseDir = normalizeOutputBaseDir(sparkProperties.getDefaultOutputDir());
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
        String suffix = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
                .withZone(java.time.ZoneOffset.UTC)
                .format(Instant.now());
        return baseDir + "/" + safeName + "-" + suffix;
    }

    private String normalizeOutputBaseDir(String value) {
        String baseDir = requireHdfsPath(value, "Spark default output directory must not be empty");
        while (baseDir.length() > 1 && baseDir.endsWith("/")) {
            baseDir = baseDir.substring(0, baseDir.length() - 1);
        }
        return baseDir;
    }

    private CapturedOutput readStream(java.io.InputStream stream) throws IOException {
        StringBuilder full = new StringBuilder();
        List<String> tail = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                full.append(line).append('\n');
                tail.add(line);
                if (tail.size() > TAIL_LINES) {
                    tail.remove(0);
                }
            }
        }
        return new CapturedOutput(full.toString(), String.join("\n", tail));
    }

    private String requireHdfsPath(String path, String message) {
        if (path == null || path.trim().isEmpty()) {
            throw new HdfsOperationException(message);
        }
        String normalized = path.trim().replace('\\', '/');
        if (!normalized.startsWith("/") && !normalized.startsWith("hdfs://")) {
            throw new HdfsOperationException("Spark path must start with / or hdfs://: " + path);
        }
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static final class CapturedOutput {
        private final String full;
        private final String tail;

        private CapturedOutput(String full, String tail) {
            this.full = full;
            this.tail = tail;
        }

        private String full() {
            return full;
        }

        private String tail() {
            return tail;
        }
    }

    static final class SparkJobRecord {
        private final String jobId;
        private final String inputPath;
        private final String outputPath;
        private final int bucketMinutes;
        private final Instant submittedAt = Instant.now();
        private volatile Instant startedAt;
        private volatile Instant finishedAt;
        private volatile long durationMs;
        private volatile SparkJobStatus status = SparkJobStatus.PENDING;
        private volatile String yarnAppId;
        private volatile String stdoutTail;
        private volatile String stderrTail;
        private volatile String errorMessage;

        SparkJobRecord(String jobId, String inputPath, String outputPath, int bucketMinutes) {
            this.jobId = jobId;
            this.inputPath = inputPath;
            this.outputPath = outputPath;
            this.bucketMinutes = bucketMinutes;
        }

        private SparkJobResponse toResponse() {
            return new SparkJobResponse(jobId, yarnAppId, status, inputPath, outputPath, submittedAt,
                    startedAt, finishedAt, durationMs, stdoutTail, stderrTail, errorMessage);
        }
    }
}
