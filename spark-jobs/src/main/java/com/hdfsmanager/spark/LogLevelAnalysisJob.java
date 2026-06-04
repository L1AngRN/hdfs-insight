package com.hdfsmanager.spark;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.apache.spark.SparkConf;
import org.apache.spark.api.java.JavaPairRDD;
import org.apache.spark.api.java.JavaRDD;
import org.apache.spark.api.java.JavaSparkContext;
import scala.Tuple2;

import java.io.IOException;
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
 *   bucket.minutes, timestamp.zone, hbase.enabled, hbase.zookeeper.quorum,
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
        ZoneId timestampZone = ZoneId.of(options.getOrDefault("timestamp.zone", DEFAULT_TIMESTAMP_ZONE));
        long bucketMillis = bucketMinutes * 60_000L;

        long startedAt = System.currentTimeMillis();

        SparkConf conf = new SparkConf().setAppName("HdfsLogLevelAnalysisJob");
        try (JavaSparkContext sparkContext = new JavaSparkContext(conf)) {
            JavaRDD<ParsedLogLine> parsedLines = sparkContext.textFile(inputPath)
                    .map(line -> parseLogLine(line, timestampZone))
                    .cache();

            JavaPairRDD<String, Long> counts = parsedLines
                    .mapToPair(line -> new Tuple2<>(line.level, 1L))
                    .reduceByKey(Long::sum);

            Map<String, Long> aggregated = emptyLevelCounts();
            for (Tuple2<String, Long> entry : counts.collect()) {
                aggregated.put(entry._1(), entry._2());
            }

            long totalLines = parsedLines.count();
            long timestampMatchedLines = parsedLines.filter(line -> line.timestampMillis != null).count();
            long timestampUnmatchedLines = totalLines - timestampMatchedLines;

            JavaPairRDD<String, Long> bucketCounts = parsedLines
                    .filter(line -> line.timestampMillis != null)
                    .mapToPair(line -> {
                        long bucketStartMillis = line.timestampMillis - line.timestampMillis % bucketMillis;
                        return new Tuple2<>(bucketStartMillis + "\t" + line.level, 1L);
                    })
                    .reduceByKey(Long::sum);

            List<TimeBucketCount> timeSeries = buildTimeSeries(bucketCounts.collect());

            long durationMs = System.currentTimeMillis() - startedAt;
            Instant capturedAt = Instant.now();

            Map<String, Object> parseStats = new LinkedHashMap<>();
            parseStats.put("totalLines", totalLines);
            parseStats.put("timestampMatchedLines", timestampMatchedLines);
            parseStats.put("timestampUnmatchedLines", timestampUnmatchedLines);

            Map<String, Object> resultPayload = new LinkedHashMap<>();
            resultPayload.put("path", inputPath);
            resultPayload.put("source", "spark");
            resultPayload.put("levelCounts", aggregated);
            resultPayload.put("bucketMinutes", bucketMinutes);
            resultPayload.put("timestampZone", timestampZone.getId());
            resultPayload.put("timeSeries", toPayload(timeSeries));
            resultPayload.put("parseStats", parseStats);
            resultPayload.put("durationMs", durationMs);
            resultPayload.put("capturedAt", capturedAt.toString());

            writeJsonToHdfs(sparkContext, outputPath, resultPayload);

            if (Boolean.parseBoolean(options.getOrDefault("hbase.enabled", "false"))) {
                try {
                    HBaseLogLevelWriter.write(options, inputPath, aggregated, durationMs, capturedAt);
                } catch (Exception exception) {
                    System.err.println("[LogLevelAnalysisJob] HBase write failed: " + exception.getMessage());
                }
            }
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
        return null;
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

    private static Map<String, Long> emptyLevelCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String level : LEVELS) {
            counts.put(level, 0L);
        }
        return counts;
    }

    private static List<TimeBucketCount> buildTimeSeries(List<Tuple2<String, Long>> collectedCounts) {
        Map<Long, Map<String, Long>> countsByBucket = new LinkedHashMap<>();
        for (Tuple2<String, Long> entry : collectedCounts) {
            String[] parts = entry._1().split("\t", 2);
            if (parts.length != 2) {
                continue;
            }
            long bucketStartMillis = Long.parseLong(parts[0]);
            String level = normalizeLevel(parts[1]);
            countsByBucket.computeIfAbsent(bucketStartMillis, key -> emptyLevelCounts())
                    .put(level, entry._2());
        }

        List<TimeBucketCount> timeSeries = new ArrayList<>();
        countsByBucket.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> timeSeries.add(new TimeBucketCount(entry.getKey(), entry.getValue())));
        return timeSeries;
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

    private static void writeJsonToHdfs(JavaSparkContext sparkContext, String outputPath,
                                        Map<String, Object> payload) throws IOException {
        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
        org.apache.hadoop.conf.Configuration hadoopConf = sparkContext.hadoopConfiguration();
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
