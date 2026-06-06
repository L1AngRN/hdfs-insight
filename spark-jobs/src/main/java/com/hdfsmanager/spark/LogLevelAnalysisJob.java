package com.hdfsmanager.spark;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileStatus;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.spark.SparkConf;
import org.apache.spark.api.java.JavaSparkContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Serializable;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spark on YARN job that reads HDFS log files in a distributed way, classifies each line by log
 * level, aggregates full-file level counts, and aggregates per-time-bucket level counts by parsing
 * timestamps from the log content. The result is written to HDFS as JSON and optionally pushed to
 * HBase via the companion {@link HBaseLogLevelWriter} utility.
 *
 * Required arguments (positional):
 *   args[0] = inputPath  (HDFS path to a log file or a directory of log files)
 *   args[1] = outputPath (HDFS path to write the JSON result)
 *
 * Optional arguments (key=value):
 *   bucket.minutes, max.bytes, timestamp.zone, job.id, hbase.enabled, hbase.zookeeper.quorum,
 *   hbase.zookeeper.port, hbase.zookeeper.znode, hbase.namespace, hbase.table
 */
public final class LogLevelAnalysisJob {

    private static final List<String> LEVELS = Arrays.asList("INFO", "WARN", "ERROR", "DEBUG", "TRACE", "OTHER");
    private static final int DEFAULT_BUCKET_MINUTES = 1;
    private static final String DEFAULT_TIMESTAMP_ZONE = "Asia/Shanghai";

    private static final Pattern[] LEVEL_PATTERNS = new Pattern[]{
            Pattern.compile("^.*\"level\"\\s*:\\s*\"(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\".*", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\[(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)]", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE):", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\\b.*", Pattern.CASE_INSENSITIVE)
    };
    private static final Pattern JSON_TIMESTAMP_PATTERN = Pattern.compile(
            "\\\"(@timestamp|timestamp|time)\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"", Pattern.CASE_INSENSITIVE);
    private static final Pattern DASH_TIMESTAMP_PATTERN = Pattern.compile(
            "\\b\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}:\\d{2}(?:[,.]\\d{1,9})?(?:Z|[+-]\\d{2}:?\\d{2})?\\b");
    private static final Pattern SLASH_TIMESTAMP_PATTERN = Pattern.compile(
            "\\b\\d{4}/\\d{2}/\\d{2} \\d{2}:\\d{2}:\\d{2}(?:[,.]\\d{1,9})?\\b");
    private static final Pattern HDFS_COMPACT_TIMESTAMP_PATTERN = Pattern.compile(
            "^(\\d{6})\\s+(\\d{6})\\s+");
    private static final DateTimeFormatter LOCAL_DASH_FORMATTER = new DateTimeFormatterBuilder()
            .appendPattern("yyyy-MM-dd HH:mm:ss")
            .optionalStart()
            .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
            .optionalEnd()
            .toFormatter(Locale.ROOT);
    private static final DateTimeFormatter LOCAL_SLASH_FORMATTER = new DateTimeFormatterBuilder()
            .appendPattern("yyyy/MM/dd HH:mm:ss")
            .optionalStart()
            .appendFraction(ChronoField.NANO_OF_SECOND, 1, 9, true)
            .optionalEnd()
            .toFormatter(Locale.ROOT);

    private LogLevelAnalysisJob() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            throw new IllegalArgumentException(
                    "Usage: LogLevelAnalysisJob <inputPath> <outputPath> [key=value ...]");
        }
        String inputPath = args[0];
        String outputPath = args[1];
        Map<String, String> options = parseOptions(args, 2);
        int bucketMinutes = parsePositiveInt(options.get("bucket.minutes"), DEFAULT_BUCKET_MINUTES);
        Long maxBytes = parsePositiveLong(options.get("max.bytes"));
        ZoneId timestampZone = ZoneId.of(options.getOrDefault("timestamp.zone", DEFAULT_TIMESTAMP_ZONE));
        long bucketMillis = bucketMinutes * 60_000L;

        long startedAt = System.currentTimeMillis();

        SparkConf conf = new SparkConf().setAppName("HdfsLogLevelAnalysisJob");
        try (JavaSparkContext sparkContext = new JavaSparkContext(conf)) {
            AnalysisResult analysis = maxBytes == null
                    ? analyzeFullInput(sparkContext, inputPath, timestampZone, bucketMillis)
                    : analyzeBoundedInput(sparkContext.hadoopConfiguration(), inputPath, maxBytes, timestampZone,
                    bucketMillis);
            writeResult(sparkContext.hadoopConfiguration(), options, inputPath, outputPath, bucketMinutes, timestampZone,
                    maxBytes, startedAt, analysis);
        }
    }

    static String matchLevel(String line) {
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

    static Long parseTimestampMillis(String line, ZoneId defaultZone) {
        if (line == null || line.isEmpty()) {
            return null;
        }
        Matcher jsonMatcher = JSON_TIMESTAMP_PATTERN.matcher(line);
        if (jsonMatcher.find()) {
            Long timestampMillis = parseTimestampValue(jsonMatcher.group(2), defaultZone);
            if (timestampMillis != null) {
                return timestampMillis;
            }
        }
        Matcher dashMatcher = DASH_TIMESTAMP_PATTERN.matcher(line);
        if (dashMatcher.find()) {
            Long timestampMillis = parseTimestampValue(dashMatcher.group(), defaultZone);
            if (timestampMillis != null) {
                return timestampMillis;
            }
        }
        Matcher slashMatcher = SLASH_TIMESTAMP_PATTERN.matcher(line);
        if (slashMatcher.find()) {
            return parseTimestampValue(slashMatcher.group(), defaultZone);
        }
        Matcher hdfsCompactMatcher = HDFS_COMPACT_TIMESTAMP_PATTERN.matcher(line);
        if (hdfsCompactMatcher.find()) {
            return parseHdfsCompactTimestamp(hdfsCompactMatcher.group(1), hdfsCompactMatcher.group(2), defaultZone);
        }
        return null;
    }

    private static AnalysisResult analyzeFullInput(JavaSparkContext sparkContext, String inputPath, ZoneId timestampZone,
                                                   long bucketMillis) throws IOException {
        Path path = new Path(inputPath);
        Configuration hadoopConf = sparkContext.hadoopConfiguration();
        FileSystem fileSystem = path.getFileSystem(hadoopConf);
        FileStatus status = fileSystem.getFileStatus(path);
        if (status.isFile()) {
            return analyzeWholeFileInput(hadoopConf, inputPath, timestampZone, bucketMillis);
        }

        List<PartitionAnalysis> partitions = sparkContext.textFile(inputPath)
                .mapPartitions(lines -> {
                    PartitionAnalysis partition = new PartitionAnalysis();
                    while (lines.hasNext()) {
                        partition.add(parseLogLine(lines.next(), timestampZone), bucketMillis);
                    }
                    List<PartitionAnalysis> result = new ArrayList<>();
                    result.add(partition);
                    return result.iterator();
                })
                .collect();

        PartitionAnalysis merged = new PartitionAnalysis();
        for (PartitionAnalysis partition : partitions) {
            merged.merge(partition);
        }
        return merged.toAnalysisResult();
    }

    private static AnalysisResult analyzeWholeFileInput(Configuration hadoopConf, String inputPath, ZoneId timestampZone,
                                                       long bucketMillis) throws IOException {
        Path path = new Path(inputPath);
        FileSystem fileSystem = path.getFileSystem(hadoopConf);
        FileStatus status = fileSystem.getFileStatus(path);
        if (!status.isFile()) {
            throw new IOException("Full Spark analysis stream mode only supports file input: " + inputPath);
        }

        PartitionAnalysis analysis = new PartitionAnalysis();
        try (FSDataInputStream inputStream = fileSystem.open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String rawLine;
            while ((rawLine = reader.readLine()) != null) {
                analysis.add(parseLogLine(rawLine, timestampZone), bucketMillis);
            }
        }
        return analysis.toAnalysisResult();
    }

    private static AnalysisResult analyzeBoundedInput(Configuration hadoopConf, String inputPath, long maxBytes,
                                                     ZoneId timestampZone, long bucketMillis) throws IOException {
        Path path = new Path(inputPath);
        FileSystem fileSystem = path.getFileSystem(hadoopConf);
        FileStatus status = fileSystem.getFileStatus(path);
        if (!status.isFile()) {
            throw new IOException("Bounded Spark analysis only supports file input: " + inputPath);
        }

        long startOffset = Math.max(0L, status.getLen() - maxBytes);
        Map<String, Long> aggregated = emptyLevelCounts();
        Map<Long, Map<String, Long>> bucketCounts = new LinkedHashMap<>();
        long totalLines = 0L;
        long timestampMatchedLines = 0L;

        try (FSDataInputStream inputStream = fileSystem.open(path);
             BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            inputStream.seek(startOffset);
            if (startOffset > 0) {
                reader.readLine();
            }
            String rawLine;
            while ((rawLine = reader.readLine()) != null) {
                ParsedLogLine line = parseLogLine(rawLine, timestampZone);
                aggregated.merge(line.level, 1L, Long::sum);
                totalLines++;
                if (line.timestampMillis != null) {
                    timestampMatchedLines++;
                    long bucketStartMillis = line.timestampMillis - line.timestampMillis % bucketMillis;
                    bucketCounts.computeIfAbsent(bucketStartMillis, key -> emptyLevelCounts())
                            .merge(line.level, 1L, Long::sum);
                }
            }
        }

        List<TimeBucketCount> timeSeries = new ArrayList<>();
        bucketCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> timeSeries.add(new TimeBucketCount(entry.getKey(), entry.getValue())));
        long timestampUnmatchedLines = totalLines - timestampMatchedLines;
        return new AnalysisResult(aggregated, totalLines, timestampMatchedLines, timestampUnmatchedLines, timeSeries);
    }

    private static void writeResult(Configuration hadoopConf, Map<String, String> options, String inputPath,
                                    String outputPath, int bucketMinutes, ZoneId timestampZone, Long maxBytes,
                                    long startedAt, AnalysisResult analysis) throws IOException {
        long durationMs = System.currentTimeMillis() - startedAt;
        Instant capturedAt = Instant.now();

        Map<String, Object> parseStats = new LinkedHashMap<>();
        parseStats.put("totalLines", analysis.totalLines);
        parseStats.put("timestampMatchedLines", analysis.timestampMatchedLines);
        parseStats.put("timestampUnmatchedLines", analysis.timestampUnmatchedLines);
        parseStats.put("maxBytes", maxBytes);

        Map<String, Object> resultPayload = new LinkedHashMap<>();
        resultPayload.put("path", inputPath);
        resultPayload.put("source", "spark");
        resultPayload.put("levelCounts", analysis.aggregated);
        resultPayload.put("bucketMinutes", bucketMinutes);
        resultPayload.put("timestampZone", timestampZone.getId());
        resultPayload.put("timeSeries", toPayload(analysis.timeSeries));
        resultPayload.put("parseStats", parseStats);
        resultPayload.put("durationMs", durationMs);
        resultPayload.put("capturedAt", capturedAt.toString());

        writeJsonToHdfs(hadoopConf, outputPath, resultPayload);

        if (Boolean.parseBoolean(options.getOrDefault("hbase.enabled", "false"))) {
            try {
                String jobId = options.getOrDefault("job.id", "spark-job-" + System.currentTimeMillis());
                HBaseLogLevelWriter.write(options, jobId, inputPath, analysis.aggregated, durationMs, capturedAt);
            } catch (Exception exception) {
                System.err.println("[LogLevelAnalysisJob] HBase write failed: " + exception.getMessage());
            }
        }
    }

    private static ParsedLogLine parseLogLine(String line, ZoneId defaultZone) {
        return new ParsedLogLine(matchLevel(line), parseTimestampMillis(line, defaultZone));
    }

    private static Long parseTimestampValue(String rawValue, ZoneId defaultZone) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return null;
        }
        String value = rawValue.trim().replace(',', '.');
        String offsetValue = normalizeOffset(value);
        if (offsetValue.endsWith("Z") || offsetValue.matches("^.*[+-]\\d{2}:\\d{2}$")) {
            try {
                return OffsetDateTime.parse(offsetValue, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                        .toInstant()
                        .toEpochMilli();
            } catch (DateTimeParseException ignored) {
                // Fall back to local formats below.
            }
        }

        String localValue = value.replace('T', ' ');
        try {
            return LocalDateTime.parse(localValue, LOCAL_DASH_FORMATTER)
                    .atZone(defaultZone)
                    .toInstant()
                    .toEpochMilli();
        } catch (DateTimeParseException ignored) {
            // Try slash-separated local timestamps.
        }
        try {
            return LocalDateTime.parse(localValue, LOCAL_SLASH_FORMATTER)
                    .atZone(defaultZone)
                    .toInstant()
                    .toEpochMilli();
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String normalizeOffset(String value) {
        if (value.matches("^.*[+-]\\d{4}$")) {
            return value.substring(0, value.length() - 2) + ":" + value.substring(value.length() - 2);
        }
        return value;
    }

    private static Long parseHdfsCompactTimestamp(String dateStr, String timeStr, ZoneId defaultZone) {
        try {
            int year = 2000 + Integer.parseInt(dateStr.substring(0, 2));
            int month = Integer.parseInt(dateStr.substring(2, 4));
            int day = Integer.parseInt(dateStr.substring(4, 6));
            int hour = Integer.parseInt(timeStr.substring(0, 2));
            int minute = Integer.parseInt(timeStr.substring(2, 4));
            int second = Integer.parseInt(timeStr.substring(4, 6));
            return LocalDateTime.of(year, month, day, hour, minute, second)
                    .atZone(defaultZone)
                    .toInstant()
                    .toEpochMilli();
        } catch (Exception e) {
            return null;
        }
    }

    private static Map<String, Long> emptyLevelCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String level : LEVELS) {
            counts.put(level, 0L);
        }
        return counts;
    }

    private static List<Map<String, Object>> toPayload(List<TimeBucketCount> timeSeries) {
        List<Map<String, Object>> payload = new ArrayList<>();
        for (TimeBucketCount bucket : timeSeries) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("bucketStart", Instant.ofEpochMilli(bucket.bucketStartMillis).toString());
            item.put("levelCounts", bucket.levelCounts);
            payload.add(item);
        }
        return payload;
    }

    private static int parsePositiveInt(String value, int defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return parsed > 0 ? parsed : defaultValue;
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private static Long parsePositiveLong(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String normalizeLevel(String rawLevel) {
        if (rawLevel == null) {
            return "OTHER";
        }
        String level = rawLevel.toUpperCase(Locale.ROOT);
        if ("WARNING".equals(level)) {
            return "WARN";
        }
        return LEVELS.contains(level) ? level : "OTHER";
    }

    private static Map<String, String> parseOptions(String[] args, int startIndex) {
        Map<String, String> options = new HashMap<>();
        for (int i = startIndex; i < args.length; i++) {
            String token = args[i];
            int separator = token.indexOf('=');
            if (separator > 0 && separator < token.length() - 1) {
                options.put(token.substring(0, separator).trim(), token.substring(separator + 1).trim());
            }
        }
        return options;
    }

    private static void writeJsonToHdfs(Configuration hadoopConf, String outputPath,
                                        Map<String, Object> payload) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
        Path path = new Path(outputPath);
        FileSystem fileSystem = path.getFileSystem(hadoopConf);
        if (fileSystem.exists(path)) {
            fileSystem.delete(path, true);
        }
        try (FSDataOutputStream outputStream = fileSystem.create(path, true);
             Writer writer = new OutputStreamWriter(outputStream, StandardCharsets.UTF_8)) {
            writer.write(json);
        }
    }

    private static final class PartitionAnalysis implements Serializable {
        private static final long serialVersionUID = 1L;

        private final Map<String, Long> aggregated = emptyLevelCounts();
        private final Map<Long, Map<String, Long>> bucketCounts = new LinkedHashMap<>();
        private long totalLines;
        private long timestampMatchedLines;

        private void add(ParsedLogLine line, long bucketMillis) {
            aggregated.merge(line.level, 1L, Long::sum);
            totalLines++;
            if (line.timestampMillis != null) {
                timestampMatchedLines++;
                long bucketStartMillis = line.timestampMillis - line.timestampMillis % bucketMillis;
                bucketCounts.computeIfAbsent(bucketStartMillis, key -> emptyLevelCounts())
                        .merge(line.level, 1L, Long::sum);
            }
        }

        private void merge(PartitionAnalysis other) {
            if (other == null) {
                return;
            }
            for (Map.Entry<String, Long> entry : other.aggregated.entrySet()) {
                aggregated.merge(normalizeLevel(entry.getKey()), entry.getValue(), Long::sum);
            }
            for (Map.Entry<Long, Map<String, Long>> bucketEntry : other.bucketCounts.entrySet()) {
                Map<String, Long> target = bucketCounts.computeIfAbsent(bucketEntry.getKey(), key -> emptyLevelCounts());
                for (Map.Entry<String, Long> levelEntry : bucketEntry.getValue().entrySet()) {
                    target.merge(normalizeLevel(levelEntry.getKey()), levelEntry.getValue(), Long::sum);
                }
            }
            totalLines += other.totalLines;
            timestampMatchedLines += other.timestampMatchedLines;
        }

        private AnalysisResult toAnalysisResult() {
            List<TimeBucketCount> timeSeries = new ArrayList<>();
            bucketCounts.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(entry -> timeSeries.add(new TimeBucketCount(entry.getKey(), entry.getValue())));
            long timestampUnmatchedLines = totalLines - timestampMatchedLines;
            return new AnalysisResult(aggregated, totalLines, timestampMatchedLines, timestampUnmatchedLines, timeSeries);
        }
    }

    private static final class AnalysisResult {
        private final Map<String, Long> aggregated;
        private final long totalLines;
        private final long timestampMatchedLines;
        private final long timestampUnmatchedLines;
        private final List<TimeBucketCount> timeSeries;

        private AnalysisResult(Map<String, Long> aggregated, long totalLines, long timestampMatchedLines,
                               long timestampUnmatchedLines, List<TimeBucketCount> timeSeries) {
            this.aggregated = aggregated;
            this.totalLines = totalLines;
            this.timestampMatchedLines = timestampMatchedLines;
            this.timestampUnmatchedLines = timestampUnmatchedLines;
            this.timeSeries = timeSeries;
        }
    }

    private static final class ParsedLogLine implements Serializable {
        private static final long serialVersionUID = 1L;

        private final String level;
        private final Long timestampMillis;

        private ParsedLogLine(String level, Long timestampMillis) {
            this.level = level;
            this.timestampMillis = timestampMillis;
        }
    }

    private static final class TimeBucketCount {
        private final long bucketStartMillis;
        private final Map<String, Long> levelCounts;

        private TimeBucketCount(long bucketStartMillis, Map<String, Long> levelCounts) {
            this.bucketStartMillis = bucketStartMillis;
            this.levelCounts = levelCounts;
        }
    }
}
