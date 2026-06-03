package com.hdfsmanager.spark;

import com.fasterxml.jackson.databind.ObjectMapper;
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

    static void write(Map<String, String> options, String inputPath, Map<String, Long> levelCounts,
                      long durationMs, Instant capturedAt) throws Exception {
        String quorum = required(options, "hbase.zookeeper.quorum");
        String port = options.getOrDefault("hbase.zookeeper.port", "2181");
        String znode = options.getOrDefault("hbase.zookeeper.znode", "/hbase");
        String namespace = options.getOrDefault("hbase.namespace", "hdfs_meta");
        String table = options.getOrDefault("hbase.table", "log_level_stat");

        org.apache.hadoop.conf.Configuration configuration = HBaseConfiguration.create();
        configuration.set("hbase.zookeeper.quorum", quorum);
        configuration.set("hbase.zookeeper.property.clientPort", port);
        configuration.set("zookeeper.znode.parent", znode);

        ObjectMapper mapper = new ObjectMapper();

        try (Connection connection = ConnectionFactory.createConnection(configuration);
             Table hbaseTable = connection.getTable(TableName.valueOf(namespace, table))) {
            Put put = new Put(buildRowKey(inputPath, capturedAt.toEpochMilli()));
            put.addColumn(CF_STAT, Bytes.toBytes("path"), Bytes.toBytes(inputPath));
            put.addColumn(CF_STAT, Bytes.toBytes("source"), Bytes.toBytes("spark"));
            put.addColumn(CF_STAT, Bytes.toBytes("durationMs"), Bytes.toBytes(String.valueOf(durationMs)));
            put.addColumn(CF_STAT, Bytes.toBytes("levelCounts"), Bytes.toBytes(mapper.writeValueAsString(levelCounts)));
            put.addColumn(CF_STAT, Bytes.toBytes("capturedAt"), Bytes.toBytes(capturedAt.toString()));
            hbaseTable.put(put);
        }
    }

    private static String required(Map<String, String> options, String key) {
        String value = options.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing required option " + key);
        }
        return value;
    }

    private static byte[] buildRowKey(String path, long timestampMillis) throws Exception {
        String prefix = pathHash(path);
        long reverse = Long.MAX_VALUE - timestampMillis;
        return Bytes.toBytes(prefix + "_" + String.format("%019d", reverse));
    }

    private static String pathHash(String path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("MD5");
        byte[] hash = digest.digest(path.getBytes(StandardCharsets.UTF_8));
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            builder.append(String.format("%02x", hash[i] & 0xff));
        }
        return builder.toString();
    }
}
