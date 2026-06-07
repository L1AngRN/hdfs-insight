package com.hdfsmanager.loganalysis.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelStatResponse;
import com.hdfsmanager.metadata.dto.LogLevelSnapshot;
import com.hdfsmanager.metadata.service.HBaseMetadataService;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class LogAnalysisServiceImpl implements LogAnalysisService {

    private static final long DEFAULT_MAX_BYTES = 5L * 1024L * 1024L;
    private static final long MAX_ALLOWED_BYTES = 50L * 1024L * 1024L;
    private static final List<String> LEVELS = Arrays.asList("INFO", "WARN", "ERROR", "DEBUG", "TRACE", "OTHER");
    private static final Pattern[] LEVEL_PATTERNS = new Pattern[]{
            Pattern.compile("^.*\"level\"\\s*:\\s*\"(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\".*", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\[(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)]", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE):", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\\b.*", Pattern.CASE_INSENSITIVE)
    };
    private static final List<String> UNSUPPORTED_SUFFIXES = Arrays.asList(
            ".gz", ".zip", ".bz2", ".xz", ".snappy", ".parquet", ".orc", ".avro", ".jar", ".class");

    private static final Logger LOG = LoggerFactory.getLogger(LogAnalysisServiceImpl.class);

    private final HdfsFileSystemProvider fileSystemProvider;
    private final ObjectProvider<HBaseMetadataService> metadataServiceProvider;

    public LogAnalysisServiceImpl(HdfsFileSystemProvider fileSystemProvider,
                                  ObjectProvider<HBaseMetadataService> metadataServiceProvider) {
        this.fileSystemProvider = fileSystemProvider;
        this.metadataServiceProvider = metadataServiceProvider;
    }

    @Override
    public LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample) {
        return analyzeLevels(path, maxBytes, sample, true);
    }

    @Override
    public LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample, boolean persistToHBase) {
        String targetPath = requireHdfsPath(path, "HDFS log path must not be empty");
        String sampleMode = sample == null || sample.trim().isEmpty() ? "tail" : sample.trim().toLowerCase(Locale.ROOT);
        if (!"tail".equals(sampleMode)) {
            throw new HdfsOperationException("Only tail log sampling is supported");
        }
        rejectUnsupportedType(targetPath);
        long limit = normalizeMaxBytes(maxBytes);
        long startedAt = System.currentTimeMillis();
        LOG.info("Log level single-machine analysis started: path={}, maxBytes={}", targetPath, limit);
        try (FileSystem fileSystem = createFileSystem()) {
            Path hdfsPath = new Path(targetPath);
            if (!fileSystem.exists(hdfsPath)) {
                throw new HdfsOperationException("HDFS path does not exist: " + targetPath);
            }
            FileStatus status = fileSystem.getFileStatus(hdfsPath);
            if (!status.isFile()) {
                throw new HdfsOperationException("HDFS log analysis path is not a file: " + targetPath);
            }
            long startOffset = Math.max(0, status.getLen() - limit);
            long analyzedBytes = status.getLen() - startOffset;
            LOG.info("Log level single-machine HDFS read prepared: path={}, fileSizeBytes={}, startOffset={}, analyzedBytes={}",
                    targetPath, status.getLen(), startOffset, analyzedBytes);
            Map<String, Long> counts = initialCounts();
            boolean[] matched = new boolean[]{false};
            try (FSDataInputStream inputStream = fileSystem.open(hdfsPath)) {
                inputStream.seek(startOffset);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
                    if (startOffset > 0) {
                        reader.readLine();
                    }
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String level = matchLevel(line);
                        if (!"OTHER".equals(level)) {
                            matched[0] = true;
                        }
                        counts.merge(level, 1L, Long::sum);
                    }
                }
            }
            long readDurationMs = System.currentTimeMillis() - startedAt;
            LOG.info("Log level single-machine HDFS read/analyze completed: path={}, analyzedBytes={}, durationMs={}",
                    targetPath, analyzedBytes, readDurationMs);
            if (persistToHBase) {
                persistSnapshot(targetPath, status.getLen(), analyzedBytes, counts, readDurationMs);
            }
            long totalDurationMs = System.currentTimeMillis() - startedAt;
            LOG.info("Log level single-machine analysis completed: path={}, analyzedBytes={}, readAnalyzeDurationMs={}, totalDurationMs={}",
                    targetPath, analyzedBytes, readDurationMs, totalDurationMs);
            return new LogLevelAnalysisResponse(targetPath, status.getLen(), sampleMode, startOffset, analyzedBytes,
                    limit, toStats(counts), matched[0]);
        } catch (IOException exception) {
            throw new HdfsOperationException("Failed to analyze HDFS log levels: " + targetPath, exception);
        }
    }

    private void persistSnapshot(String path, long fileSizeBytes, long analyzedBytes,
                                 Map<String, Long> counts, long durationMs) {
        HBaseMetadataService metadataService = metadataServiceProvider.getIfAvailable();
        if (metadataService == null || !metadataService.isEnabled()) {
            LOG.info("Log level single-machine HBase persistence skipped: path={}, hbaseEnabled=false", path);
            return;
        }
        long startedAt = System.currentTimeMillis();
        LOG.info("Log level single-machine HBase persistence started: path={}", path);
        try {
            String onlineJobId = "online-" + System.currentTimeMillis();
            LogLevelSnapshot snapshot = new LogLevelSnapshot(
                    path,
                    onlineJobId,
                    "online",
                    fileSizeBytes,
                    analyzedBytes,
                    new LinkedHashMap<>(counts),
                    durationMs,
                    Instant.now(),
                    null,
                    null,
                    null,
                    null);
            metadataService.saveLogLevelStat(snapshot);
            LOG.info("Log level single-machine HBase persistence completed: path={}, durationMs={}",
                    path, System.currentTimeMillis() - startedAt);
        } catch (RuntimeException exception) {
            LOG.warn("Failed to persist log level snapshot for {} after {} ms: {}",
                    path, System.currentTimeMillis() - startedAt, exception.getMessage());
        }
    }

    String matchLevel(String line) {
        if (line == null || line.isEmpty()) {
            return "OTHER";
        }
        for (Pattern pattern : LEVEL_PATTERNS) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.matches()) {
                return normalizeLevel(matcher.group(1));
            }
        }
        return "OTHER";
    }

    private String normalizeLevel(String rawLevel) {
        if (rawLevel == null) {
            return "OTHER";
        }
        String level = rawLevel.toUpperCase(Locale.ROOT);
        if ("WARNING".equals(level)) {
            return "WARN";
        }
        return LEVELS.contains(level) ? level : "OTHER";
    }

    private Map<String, Long> initialCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String level : LEVELS) {
            counts.put(level, 0L);
        }
        return counts;
    }

    private List<LogLevelStatResponse> toStats(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .map(entry -> new LogLevelStatResponse(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }

    private void rejectUnsupportedType(String path) {
        String lowerPath = path.toLowerCase(Locale.ROOT);
        for (String suffix : UNSUPPORTED_SUFFIXES) {
            if (lowerPath.endsWith(suffix)) {
                throw new HdfsOperationException("Unsupported file type for log level analysis: " + suffix);
            }
        }
    }

    private long normalizeMaxBytes(Long maxBytes) {
        if (maxBytes == null) {
            return DEFAULT_MAX_BYTES;
        }
        if (maxBytes <= 0) {
            throw new HdfsOperationException("maxBytes must be greater than 0");
        }
        return Math.min(maxBytes, MAX_ALLOWED_BYTES);
    }

    private FileSystem createFileSystem() {
        try {
            return fileSystemProvider.createFileSystem();
        } catch (IOException exception) {
            throw new HdfsOperationException("Unable to connect to HDFS", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new HdfsOperationException("Interrupted while connecting to HDFS", exception);
        }
    }

    private String requireHdfsPath(String path, String message) {
        if (path == null || path.trim().isEmpty()) {
            throw new HdfsOperationException(message);
        }
        String normalized = path.trim().replace('\\', '/');
        if (!normalized.startsWith("/")) {
            throw new HdfsOperationException("HDFS path must start with /: " + path);
        }
        while (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}

