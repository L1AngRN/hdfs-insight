package com.hdfsmanager.metadata;

import org.apache.hadoop.hbase.util.Bytes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class HBaseRowKeys {

    private static final long REVERSE_BASE = Long.MAX_VALUE;

    private HBaseRowKeys() {
    }

    public static String pathHash(String path) {
        if (path == null) {
            return "00000000";
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] hash = digest.digest(path.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                builder.append(String.format("%02x", hash[i] & 0xff));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException exception) {
            return Integer.toHexString(path.hashCode());
        }
    }

    public static String reverseTimestamp(long timestampMillis) {
        long reverse = REVERSE_BASE - timestampMillis;
        return String.format("%019d", reverse);
    }

    public static byte[] buildRowKey(String path, long timestampMillis) {
        String rowKey = pathHash(path) + "_" + reverseTimestamp(timestampMillis);
        return Bytes.toBytes(rowKey);
    }

    public static byte[] prefixRowKey(String path) {
        return Bytes.toBytes(pathHash(path) + "_");
    }

    public static long timestampFromRowKey(byte[] rowKey) {
        return timestampFromRowKeyString(Bytes.toString(rowKey));
    }

    public static long timestampFromRowKeyString(String rowKey) {
        if (rowKey == null) {
            return 0L;
        }
        int separator = rowKey.indexOf('_');
        if (separator < 0 || separator + 1 >= rowKey.length()) {
            return 0L;
        }
        try {
            long reverse = Long.parseLong(rowKey.substring(separator + 1));
            return REVERSE_BASE - reverse;
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }
}
