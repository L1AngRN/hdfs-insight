package com.hdfsmanager.spark.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hdfsmanager.cluster.service.YarnResourceManagerClient;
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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@ConditionalOnProperty(prefix = "spark", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SparkJobServiceImpl implements SparkJobService {

    private static final Logger LOG = LoggerFactory.getLogger(SparkJobServiceImpl.class);
    private static final int TAIL_LINES = 80;
    private static final int DEFAULT_BUCKET_MINUTES = 1;
    private static final long WAIT_SLICE_MS = 1000L;
    private static final long YARN_POLL_INTERVAL_MS = 5000L;
    private static final Pattern APP_ID_PATTERN = Pattern.compile("application_\\d+_\\d+");

    private final SparkProperties sparkProperties;
    private final ObjectProvider<HBaseProperties> hbasePropertiesProvider;
    private final HdfsFileSystemProvider fileSystemProvider;
    private final ExecutorService executorService;
    private final ProcessStarter processStarter;
    private final ObjectProvider<YarnResourceManagerClient> yarnResourceManagerClientProvider;
    private final ObjectMapper objectMapper;
    private final Map<String, SparkJobRecord> jobs = new ConcurrentHashMap<>();

    @Autowired
    public SparkJobServiceImpl(SparkProperties sparkProperties,
                               ObjectProvider<HBaseProperties> hbasePropertiesProvider,
                               HdfsFileSystemProvider fileSystemProvider,
                               ObjectProvider<YarnResourceManagerClient> yarnResourceManagerClientProvider) {
        this(sparkProperties, hbasePropertiesProvider, fileSystemProvider,
                Executors.newFixedThreadPool(Math.max(1, sparkProperties.getExecutorThreads())),
                ProcessBuilder::start, yarnResourceManagerClientProvider);
    }

    SparkJobServiceImpl(SparkProperties sparkProperties,
                        ObjectProvider<HBaseProperties> hbasePropertiesProvider,
                        HdfsFileSystemProvider fileSystemProvider,
                        ExecutorService executorService) {
        this(sparkProperties, hbasePropertiesProvider, fileSystemProvider, executorService, ProcessBuilder::start, null);
    }

    SparkJobServiceImpl(SparkProperties sparkProperties,
                        ObjectProvider<HBaseProperties> hbasePropertiesProvider,
                        HdfsFileSystemProvider fileSystemProvider,
                        ExecutorService executorService,
                        ProcessStarter processStarter,
                        ObjectProvider<YarnResourceManagerClient> yarnResourceManagerClientProvider) {
        this.sparkProperties = sparkProperties;
        this.hbasePropertiesProvider = hbasePropertiesProvider;
        this.fileSystemProvider = fileSystemProvider;
        this.executorService = executorService;
        this.processStarter = processStarter;
        this.yarnResourceManagerClientProvider = yarnResourceManagerClientProvider;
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

        ensureYarnIsSafeToSubmit();
        Long maxBytes = normalizeMaxBytes(request.getMaxBytes());
        boolean internal = request.getInternal() != null && request.getInternal();

        SparkJobRecord record = new SparkJobRecord(UUID.randomUUID().toString(), inputPath, outputPath, bucketMinutes,
                maxBytes, internal);
        record.updateDiagnostic("Spark job queued");
        jobs.put(record.jobId, record);
        executorService.submit(() -> runJob(record, writeToHBase));
        return record.toResponse();
    }

    @Override
    public SparkJobResponse getJob(String jobId) {
        return requireJobRecord(jobId).toResponse();
    }

    @Override
    public SparkJobResponse cancelJob(String jobId) {
        SparkJobRecord record = requireJobRecord(jobId);
        if (record.isTerminal()) {
            return record.toResponse();
        }
        record.cancelRequested = true;
        terminateProcess(record, SparkJobStatus.CANCELLED, "Spark job cancellation requested", true);
        return record.toResponse();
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
        if (record.cancelRequested) {
            terminateProcess(record, SparkJobStatus.CANCELLED, "Spark job was cancelled before it started", false);
            return;
        }
        record.status = SparkJobStatus.RUNNING;
        record.startedAt = Instant.now();
        record.lastUpdatedAt = record.startedAt;
        record.updateDiagnostic("spark-submit process is starting");
        LOG.info("Submitting Spark job {} for input {} output {}", record.jobId, record.inputPath, record.outputPath);
        try {
            ProcessBuilder builder = new ProcessBuilder(buildSubmitCommand(record, writeToHBase));
            builder.redirectErrorStream(true);
            if (!isSshSubmitMode()) {
                builder.environment().put("SPARK_HOME", sparkProperties.getSparkHome());
                builder.environment().put("HADOOP_CONF_DIR", sparkProperties.getHadoopConfDir());
            }

            Process process = processStarter.start(builder);
            record.process = process;
            record.updateDiagnostic("spark-submit process started; waiting for YARN application id");
            startOutputReader(record, process);

            waitForProcess(record, process);
        } catch (IOException exception) {
            if (!record.isTerminal()) {
                record.status = SparkJobStatus.FAILED;
                record.errorMessage = exception.getMessage();
                record.updateDiagnostic("Spark job submission failed: " + exception.getMessage());
            }
            LOG.warn("Spark job submission failed: {}", exception.getMessage());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            if (!record.isTerminal()) {
                record.status = SparkJobStatus.FAILED;
                record.errorMessage = "Interrupted while waiting for spark-submit";
                record.updateDiagnostic(record.errorMessage);
            }
        } finally {
            finishIfNeeded(record);
        }
    }

    private void startOutputReader(SparkJobRecord record, Process process) {
        Thread outputReader = new Thread(() -> readProcessOutput(record, process),
                "spark-output-reader-" + record.jobId.substring(0, Math.min(8, record.jobId.length())));
        outputReader.setDaemon(true);
        outputReader.start();
    }

    private void readProcessOutput(SparkJobRecord record, Process process) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                record.appendStdout(line);
                String appId = extractApplicationId(line);
                if (appId != null && !appId.equals(record.yarnAppId)) {
                    record.yarnAppId = appId;
                    record.updateDiagnostic("YARN application detected: " + appId);
                    LOG.info("Spark job {} detected YARN application {}", record.jobId, appId);
                }
            }
        } catch (IOException exception) {
            if (!record.isTerminal() && !record.cancelRequested) {
                record.updateDiagnostic("Failed to read spark-submit output: " + exception.getMessage());
            }
        }
    }

    private void waitForProcess(SparkJobRecord record, Process process) throws InterruptedException {
        long timeoutMs = Math.max(1L, sparkProperties.getJobTimeoutMs());
        long deadline = System.currentTimeMillis() + timeoutMs;
        long nextYarnPollAt = 0L;
        while (true) {
            if (record.cancelRequested) {
                terminateProcess(record, SparkJobStatus.CANCELLED, "Spark job cancellation requested", true);
                return;
            }
            if (process.waitFor(WAIT_SLICE_MS, TimeUnit.MILLISECONDS)) {
                int exitCode = process.exitValue();
                if (!record.isTerminal()) {
                    record.status = exitCode == 0 ? SparkJobStatus.SUCCESS : SparkJobStatus.FAILED;
                    if (exitCode != 0) {
                        record.errorMessage = "spark-submit exit code: " + exitCode;
                    }
                    record.updateDiagnostic(exitCode == 0 ? "spark-submit finished successfully"
                            : "spark-submit failed with exit code " + exitCode);
                }
                pollYarnApplication(record, true);
                return;
            }
            long now = System.currentTimeMillis();
            if (now >= nextYarnPollAt) {
                pollYarnApplication(record, false);
                nextYarnPollAt = now + YARN_POLL_INTERVAL_MS;
            }
            if (now > deadline) {
                String message = "Spark job timed out after " + (timeoutMs / 1000) + " seconds";
                record.errorMessage = message;
                terminateProcess(record, SparkJobStatus.TIMEOUT, message, sparkProperties.isKillYarnOnTimeout());
                return;
            }
        }
    }

    private void terminateProcess(SparkJobRecord record, SparkJobStatus status, String message, boolean killYarn) {
        record.status = status;
        record.updateDiagnostic(message);
        Process process = record.process;
        if (process != null && process.isAlive()) {
            process.destroy();
            try {
                long graceMs = Math.max(0L, sparkProperties.getProcessDestroyGraceMs());
                if (!process.waitFor(graceMs, TimeUnit.MILLISECONDS) && process.isAlive()) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                if (process.isAlive()) {
                    process.destroyForcibly();
                }
            }
        }
        if (killYarn) {
            killYarnApplication(record);
        }
        finishIfNeeded(record);
    }

    private void finishIfNeeded(SparkJobRecord record) {
        if (record.finishedAt == null && record.isTerminal()) {
            record.finishedAt = Instant.now();
            Instant baseline = record.startedAt != null ? record.startedAt : record.submittedAt;
            record.durationMs = Duration.between(baseline, record.finishedAt).toMillis();
            record.lastUpdatedAt = record.finishedAt;
        }
    }

    private void pollYarnApplication(SparkJobRecord record, boolean finalPoll) {
        if (record.yarnAppId == null || record.yarnAppId.trim().isEmpty()) {
            return;
        }
        YarnResourceManagerClient yarnClient = yarnClient();
        if (yarnClient == null) {
            return;
        }
        try {
            JsonNode root = yarnClient.getApplication(record.yarnAppId);
            JsonNode app = root != null && root.has("app") ? root.get("app") : root;
            if (app == null || app.isMissingNode()) {
                return;
            }
            record.yarnState = textValue(app, "state");
            record.yarnFinalStatus = textValue(app, "finalStatus");
            record.trackingUrl = textValue(app, "trackingUrl");
            String diagnostics = textValue(app, "diagnostics");
            // 只在作业未成功时更新诊断信息，避免成功后被YARN的中间状态覆盖
            if (record.status != SparkJobStatus.SUCCESS) {
                if (diagnostics != null && !diagnostics.trim().isEmpty()) {
                    record.updateDiagnostic(diagnostics.trim());
                } else if (record.yarnState != null) {
                    record.updateDiagnostic("YARN state: " + record.yarnState);
                }
            }
            if (finalPoll) {
                LOG.info("Spark job {} final YARN state {} / {}", record.jobId, record.yarnState, record.yarnFinalStatus);
            }
        } catch (RuntimeException exception) {
            record.updateDiagnostic("Unable to query YARN application " + record.yarnAppId + ": " + exception.getMessage());
        }
    }

    private void killYarnApplication(SparkJobRecord record) {
        if (record.yarnAppId == null || record.yarnAppId.trim().isEmpty()) {
            return;
        }
        YarnResourceManagerClient yarnClient = yarnClient();
        if (yarnClient == null) {
            return;
        }
        try {
            yarnClient.killApplication(record.yarnAppId);
            record.updateDiagnostic(record.diagnosticMessage + "; YARN application kill requested");
        } catch (RuntimeException exception) {
            record.updateDiagnostic(record.diagnosticMessage + "; failed to kill YARN application: " + exception.getMessage());
        }
    }

    private YarnResourceManagerClient yarnClient() {
        return yarnResourceManagerClientProvider == null ? null : yarnResourceManagerClientProvider.getIfAvailable();
    }

    private String textValue(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asText();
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
        addSparkConf(command, "spark.executor.memoryOverhead", sparkProperties.getExecutorMemoryOverhead());
        addSparkConf(command, "spark.driver.memoryOverhead", sparkProperties.getDriverMemoryOverhead());
        addSparkConf(command, "spark.yarn.maxAppAttempts", String.valueOf(Math.max(1, sparkProperties.getYarnMaxAppAttempts())));
        addSparkConf(command, "spark.dynamicAllocation.enabled", "false");
        if (hasText(sparkProperties.getYarnArchive())) {
            addSparkConf(command, "spark.yarn.archive", sparkProperties.getYarnArchive().trim());
        }
        command.add("--name");
        command.add("HdfsLogLevelAnalysisJob-" + record.jobId);
        command.add(sparkProperties.getJobJar());
        command.add(record.inputPath);
        command.add(record.outputPath);
        command.add("bucket.minutes=" + record.bucketMinutes);
        if (record.maxBytes != null && record.maxBytes > 0) {
            command.add("max.bytes=" + record.maxBytes);
        }
        if (writeToHBase) {
            HBaseProperties hbaseProperties = hbasePropertiesProvider.getIfAvailable();
            if (hbaseProperties != null && hbaseProperties.isEnabled()) {
                command.add("job.id=" + record.jobId);
                command.add("hbase.enabled=true");
                command.add("hbase.zookeeper.quorum=" + hbaseProperties.getZookeeperQuorum());
                command.add("hbase.zookeeper.port=" + hbaseProperties.getZookeeperPort());
                command.add("hbase.zookeeper.znode=" + hbaseProperties.getZookeeperZnode());
                command.add("hbase.namespace=" + hbaseProperties.getNamespace());
            }
        }
        return command;
    }

    private void addSparkConf(List<String> command, String key, String value) {
        if (!hasText(value)) {
            return;
        }
        command.add("--conf");
        command.add(key + "=" + value.trim());
    }

    private boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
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

    private Long normalizeMaxBytes(Long requestedMaxBytes) {
        if (requestedMaxBytes == null || requestedMaxBytes <= 0) {
            return null;
        }
        long benchmarkLimit = Math.max(1L, sparkProperties.getBenchmarkMaxBytes());
        return Math.min(requestedMaxBytes, benchmarkLimit);
    }

    private void ensureYarnIsSafeToSubmit() {
        if (!sparkProperties.isRequireYarnHealthy()) {
            return;
        }
        YarnResourceManagerClient yarnClient = yarnClient();
        if (yarnClient == null) {
            throw new HdfsOperationException("YARN health check is required before Spark submit but no YARN client is available");
        }
        try {
            JsonNode runningApps = yarnClient.getApplications("RUNNING,ACCEPTED");
            int runningApplicationCount = countApplications(runningApps);
            int maxRunningApplications = Math.max(0, sparkProperties.getMaxRunningApplications());
            if (runningApplicationCount > maxRunningApplications) {
                throw new HdfsOperationException("YARN is busy: runningApplications=" + runningApplicationCount
                        + ", maxAllowed=" + maxRunningApplications);
            }

            JsonNode nodeManagers = yarnClient.getNodeManagers();
            JsonNode nodes = nodeManagers == null || nodeManagers.get("nodes") == null
                    ? null : nodeManagers.get("nodes").get("node");
            if (nodes == null || nodes.isMissingNode() || nodes.isNull() || nodes.size() == 0) {
                throw new HdfsOperationException("YARN health check failed: no NodeManager is reported RUNNING");
            }
            long now = System.currentTimeMillis();
            long staleThresholdMs = Math.max(1L, sparkProperties.getYarnNodeStaleMs());
            if (nodes.isArray()) {
                for (JsonNode node : nodes) {
                    validateYarnNode(node, now, staleThresholdMs);
                }
            } else {
                validateYarnNode(nodes, now, staleThresholdMs);
            }
        } catch (HdfsOperationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new HdfsOperationException("YARN health check failed before Spark submit: " + exception.getMessage(), exception);
        }
    }

    private int countApplications(JsonNode root) {
        if (root == null || root.get("apps") == null || root.get("apps").isNull()) {
            return 0;
        }
        JsonNode apps = root.get("apps").get("app");
        if (apps == null || apps.isNull() || apps.isMissingNode()) {
            return 0;
        }
        return apps.isArray() ? apps.size() : 1;
    }

    private void validateYarnNode(JsonNode node, long now, long staleThresholdMs) {
        String state = textValue(node, "state");
        String nodeId = textValue(node, "id");
        if (!"RUNNING".equalsIgnoreCase(state)) {
            throw new HdfsOperationException("YARN node is not RUNNING: " + nodeId + ", state=" + state);
        }
        long lastHealthUpdate = node.path("lastHealthUpdate").asLong(0L);
        if (lastHealthUpdate <= 0L || now - lastHealthUpdate > staleThresholdMs) {
            throw new HdfsOperationException("YARN node health is stale: " + nodeId);
        }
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

    interface ProcessStarter {
        Process start(ProcessBuilder builder) throws IOException;
    }

    static final class SparkJobRecord {
        private final String jobId;
        private final String inputPath;
        private final String outputPath;
        private final int bucketMinutes;
        private final Long maxBytes;
        private final boolean internal;
        private final Instant submittedAt = Instant.now();
        private final Deque<String> stdoutTailLines = new ArrayDeque<>();
        private volatile Instant startedAt;
        private volatile Instant finishedAt;
        private volatile long durationMs;
        private volatile SparkJobStatus status = SparkJobStatus.PENDING;
        private volatile String yarnAppId;
        private volatile String stderrTail;
        private volatile String errorMessage;
        private volatile String diagnosticMessage;
        private volatile String yarnState;
        private volatile String yarnFinalStatus;
        private volatile String trackingUrl;
        private volatile Instant lastUpdatedAt = submittedAt;
        private volatile Instant lastLogAt;
        private volatile Process process;
        private volatile boolean cancelRequested;

        SparkJobRecord(String jobId, String inputPath, String outputPath, int bucketMinutes, Long maxBytes, boolean internal) {
            this.jobId = jobId;
            this.inputPath = inputPath;
            this.outputPath = outputPath;
            this.bucketMinutes = bucketMinutes;
            this.maxBytes = maxBytes;
            this.internal = internal;
        }

        private synchronized void appendStdout(String line) {
            stdoutTailLines.addLast(line);
            while (stdoutTailLines.size() > TAIL_LINES) {
                stdoutTailLines.removeFirst();
            }
            lastLogAt = Instant.now();
            lastUpdatedAt = lastLogAt;
        }

        private void updateDiagnostic(String message) {
            diagnosticMessage = message;
            lastUpdatedAt = Instant.now();
        }

        private boolean isTerminal() {
            return status == SparkJobStatus.SUCCESS
                    || status == SparkJobStatus.FAILED
                    || status == SparkJobStatus.TIMEOUT
                    || status == SparkJobStatus.CANCELLED;
        }

        private synchronized String stdoutTail() {
            return String.join("\n", stdoutTailLines);
        }

        private SparkJobResponse toResponse() {
            long elapsedMs = elapsedMs();
            return new SparkJobResponse(jobId, yarnAppId, status, inputPath, outputPath, submittedAt,
                    startedAt, finishedAt, durationMs, elapsedMs, lastUpdatedAt, lastLogAt, stdoutTail(), stderrTail,
                    errorMessage, diagnosticMessage, yarnState, yarnFinalStatus, trackingUrl, internal);
        }

        private long elapsedMs() {
            Instant baseline = startedAt != null ? startedAt : submittedAt;
            Instant end = finishedAt != null ? finishedAt : Instant.now();
            return Math.max(0L, Duration.between(baseline, end).toMillis());
        }
    }
}
