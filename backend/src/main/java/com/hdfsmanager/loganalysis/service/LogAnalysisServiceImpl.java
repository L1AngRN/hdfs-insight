package com.hdfsmanager.loganalysis.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelStatResponse;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2}.*\\b(INFO|WARN|ERROR|DEBUG|TRACE)\\b"),
            Pattern.compile("^.*\\[(INFO|WARN|ERROR|DEBUG|TRACE)]"),
            Pattern.compile("^.*\\b(INFO|WARN|ERROR|DEBUG|TRACE):"),
            Pattern.compile("^.*\"level\"\\s*:\\s*\"(INFO|WARN|ERROR|DEBUG|TRACE)\".*")
    };
    private static final List<String> UNSUPPORTED_SUFFIXES = Arrays.asList(
            ".gz", ".zip", ".bz2", ".xz", ".snappy", ".parquet", ".orc", ".avro", ".jar", ".class");

    private final HdfsFileSystemProvider fileSystemProvider;

    public LogAnalysisServiceImpl(HdfsFileSystemProvider fileSystemProvider) {
        this.fileSystemProvider = fileSystemProvider;
    }

    @Override
    public LogLevelAnalysisResponse analyzeLevels(String path, Long maxBytes, String sample) {
        String targetPath = requireHdfsPath(path, "HDFS log path must not be empty");
        String sampleMode = sample == null || sample.trim().isEmpty() ? "tail" : sample.trim().toLowerCase(Locale.ROOT);
        if (!"tail".equals(sampleMode)) {
            throw new HdfsOperationException("Only tail log sampling is supported");
        }
        rejectUnsupportedType(targetPath);
        long limit = normalizeMaxBytes(maxBytes);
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
            return new LogLevelAnalysisResponse(targetPath, status.getLen(), sampleMode, startOffset, analyzedBytes,
                    limit, toStats(counts), matched[0]);
        } catch (IOException exception) {
            throw new HdfsOperationException("Failed to analyze HDFS log levels: " + targetPath, exception);
        }
    }

    private String matchLevel(String line) {
        if (line == null || line.isEmpty()) {
            return "OTHER";
        }
        for (Pattern pattern : LEVEL_PATTERNS) {
            Matcher matcher = pattern.matcher(line);
            if (matcher.matches()) {
                return matcher.group(1);
            }
        }
        return "OTHER";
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
