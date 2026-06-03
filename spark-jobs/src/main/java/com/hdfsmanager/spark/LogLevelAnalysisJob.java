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
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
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
 * level, and aggregates the level counts. The result is written to HDFS as JSON and optionally
 * pushed to HBase via the companion {@link HBaseLogLevelWriter} utility.
 *
 * Required arguments (positional):
 *   args[0] = inputPath  (HDFS path to a log file or a directory of log files)
 *   args[1] = outputPath (HDFS path to write the JSON result)
 *
 * Optional arguments (key=value):
 *   hbase.enabled, hbase.zookeeper.quorum, hbase.zookeeper.port, hbase.zookeeper.znode,
 *   hbase.namespace, hbase.table
 */
public final class LogLevelAnalysisJob {

    private static final List<String> LEVELS = Arrays.asList("INFO", "WARN", "ERROR", "DEBUG", "TRACE", "OTHER");

    private static final Pattern[] LEVEL_PATTERNS = new Pattern[]{
            Pattern.compile("^.*\"level\"\\s*:\\s*\"(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\".*", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\[(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)]", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE):", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^.*\\b(INFO|WARN|WARNING|ERROR|DEBUG|TRACE)\\b.*", Pattern.CASE_INSENSITIVE)
    };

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

        long startedAt = System.currentTimeMillis();

        SparkConf conf = new SparkConf().setAppName("HdfsLogLevelAnalysisJob");
        try (JavaSparkContext sparkContext = new JavaSparkContext(conf)) {
            JavaRDD<String> lines = sparkContext.textFile(inputPath);

            JavaPairRDD<String, Long> counts = lines
                    .mapToPair(line -> new Tuple2<>(matchLevel(line), 1L))
                    .reduceByKey(Long::sum);

            Map<String, Long> aggregated = new LinkedHashMap<>();
            for (String level : LEVELS) {
                aggregated.put(level, 0L);
            }
            for (Tuple2<String, Long> entry : counts.collect()) {
                aggregated.put(entry._1(), entry._2());
            }

            long durationMs = System.currentTimeMillis() - startedAt;
            Instant capturedAt = Instant.now();

            Map<String, Object> resultPayload = new LinkedHashMap<>();
            resultPayload.put("path", inputPath);
            resultPayload.put("source", "spark");
            resultPayload.put("levelCounts", aggregated);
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
}
