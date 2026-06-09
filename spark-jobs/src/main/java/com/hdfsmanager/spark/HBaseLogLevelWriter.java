package com.hdfsmanager.spark;

import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.util.Bytes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;

/**
 * Helper that writes the Spark log level analysis snapshot into the HBase
 * `hdfs_meta:log_level_stat` table using the same RowKey scheme
 * (pathHash + reverseTimestamp) as the online backend service so the snapshots
 * coexist on the trend chart.
 */
final class HBaseLogLevelWriter {

    private static final byte[] CF_STAT = Bytes.toBytes("stat");

    private HBaseLogLevelWriter() {
    }

    static void write(Map<String, String> options, String jobId, String inputPath, Map<String, Long> levelCounts,
                      long durationMs, Instant capturedAt) throws Exception {
        String quorum = required(options, "hbase.zookeeper.quorum");
        String port = options.getOrDefault("hbase.zookeeper.port", "2181");
        String znode = options.getOrDefault("hbase.zookeeper.znode", "/hbase");
        String namespace = options.getOrDefault("hbase.namespace", "hdfs_meta");
        String table = options.getOrDefault("hbase.table", "log_level_stat");

        Configuration hbaseConf = HBaseConfiguration.create();
        hbaseConf.set("hbase.zookeeper.quorum", quorum);
        hbaseConf.set("hbase.zookeeper.property.clientPort", port);
        hbaseConf.set("zookeeper.znode.parent", znode);

        try (Connection connection = ConnectionFactory.createConnection(hbaseConf);
             Table hbaseTable = connection.getTable(TableName.valueOf(namespace, table))) {
            byte[] rowKey = buildRowKey(inputPath, capturedAt);
            Put put = new Put(rowKey);
            put.addColumn(CF_STAT, Bytes.toBytes("path"), Bytes.toBytes(inputPath));
            put.addColumn(CF_STAT, Bytes.toBytes("job_id"), Bytes.toBytes(jobId));
            put.addColumn(CF_STAT, Bytes.toBytes("source"), Bytes.toBytes("spark"));
            put.addColumn(CF_STAT, Bytes.toBytes("duration_ms"), Bytes.toBytes(durationMs));
            put.addColumn(CF_STAT, Bytes.toBytes("captured_at"), Bytes.toBytes(capturedAt.toString()));
            for (Map.Entry<String, Long> entry : levelCounts.entrySet()) {
                put.addColumn(CF_STAT, Bytes.toBytes("level_" + entry.getKey().toLowerCase()),
                        Bytes.toBytes(entry.getValue()));
            }
            hbaseTable.put(put);
            System.out.println("[HBaseLogLevelWriter] Wrote snapshot for " + inputPath + " with jobId " + jobId);
        }
    }

    private static byte[] buildRowKey(String path, Instant capturedAt) throws Exception {
        MessageDigest md5 = MessageDigest.getInstance("MD5");
        byte[] pathHash = md5.digest(path.getBytes(StandardCharsets.UTF_8));
        String pathHashHex = bytesToHex(pathHash).substring(0, 8);
        long reverseTimestamp = Long.MAX_VALUE - capturedAt.toEpochMilli();
        return Bytes.toBytes(pathHashHex + "_" + reverseTimestamp);
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private static String required(Map<String, String> options, String key) {
        String value = options.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Required option missing: " + key);
        }
        return value.trim();
    }
}
