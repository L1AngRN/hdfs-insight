package com.hdfsmanager.metadata.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hdfsmanager.common.error.HBaseOperationException;
import com.hdfsmanager.config.HBaseProperties;
import com.hdfsmanager.metadata.HBaseRowKeys;
import com.hdfsmanager.metadata.HBaseSchema;
import com.hdfsmanager.metadata.dto.DirectoryAnalysisSnapshot;
import com.hdfsmanager.metadata.dto.FileMetadataSnapshot;
import com.hdfsmanager.metadata.dto.LogLevelSnapshot;
import com.hdfsmanager.metadata.dto.MetadataHistoryEntry;
import org.apache.hadoop.hbase.Cell;
import org.apache.hadoop.hbase.CellUtil;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.Put;
import org.apache.hadoop.hbase.client.Result;
import org.apache.hadoop.hbase.client.ResultScanner;
import org.apache.hadoop.hbase.client.Scan;
import org.apache.hadoop.hbase.client.Table;
import org.apache.hadoop.hbase.filter.PageFilter;
import org.apache.hadoop.hbase.util.Bytes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@ConditionalOnBean(Connection.class)
@ConditionalOnProperty(prefix = "hbase", name = "enabled", havingValue = "true", matchIfMissing = true)
public class HBaseMetadataServiceImpl implements HBaseMetadataService {

    private static final Logger LOG = LoggerFactory.getLogger(HBaseMetadataServiceImpl.class);
    private static final int MAX_QUERY_LIMIT = 200;

    private final Connection connection;
    private final HBaseProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public HBaseMetadataServiceImpl(Connection connection, HBaseProperties properties) {
        this.connection = connection;
        this.properties = properties;
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public void saveFileMetadata(FileMetadataSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        long timestamp = snapshot.getCapturedAt() != null
                ? snapshot.getCapturedAt().toEpochMilli()
                : System.currentTimeMillis();
        Put put = new Put(HBaseRowKeys.buildRowKey(snapshot.getPath(), timestamp));
        addColumn(put, HBaseSchema.CF_INFO, "path", snapshot.getPath());
        addColumn(put, HBaseSchema.CF_INFO, "sizeBytes", String.valueOf(snapshot.getSizeBytes()));
        addColumn(put, HBaseSchema.CF_INFO, "replication", String.valueOf(snapshot.getReplication()));
        addColumn(put, HBaseSchema.CF_INFO, "blockSize", String.valueOf(snapshot.getBlockSize()));
        addColumn(put, HBaseSchema.CF_INFO, "owner", snapshot.getOwner());
        addColumn(put, HBaseSchema.CF_INFO, "group", snapshot.getGroup());
        addColumn(put, HBaseSchema.CF_INFO, "permission", snapshot.getPermission());
        addColumn(put, HBaseSchema.CF_INFO, "modificationTime",
                snapshot.getModificationTime() != null ? snapshot.getModificationTime().toString() : "");
        addColumn(put, HBaseSchema.CF_INFO, "capturedAt", Instant.ofEpochMilli(timestamp).toString());
        addColumn(put, HBaseSchema.CF_BLOCK, "blockCount", String.valueOf(snapshot.getBlockCount()));
        addColumn(put, HBaseSchema.CF_BLOCK, "blockInstanceCount", String.valueOf(snapshot.getBlockInstanceCount()));
        addColumn(put, HBaseSchema.CF_BLOCK, "blockHosts", toJson(snapshot.getBlockHosts()));
        executePut(HBaseSchema.fileMetadataTable(properties.getNamespace()), put);
    }

    @Override
    public void saveDirectoryAnalysis(DirectoryAnalysisSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        long timestamp = snapshot.getCapturedAt() != null
                ? snapshot.getCapturedAt().toEpochMilli()
                : System.currentTimeMillis();
        Put put = new Put(HBaseRowKeys.buildRowKey(snapshot.getPath(), timestamp));
        addColumn(put, HBaseSchema.CF_STAT, "path", snapshot.getPath());
        addColumn(put, HBaseSchema.CF_STAT, "scannedFileCount", String.valueOf(snapshot.getScannedFileCount()));
        addColumn(put, HBaseSchema.CF_STAT, "totalBlockCount", String.valueOf(snapshot.getTotalBlockCount()));
        addColumn(put, HBaseSchema.CF_STAT, "totalBlockInstanceCount",
                String.valueOf(snapshot.getTotalBlockInstanceCount()));
        addColumn(put, HBaseSchema.CF_STAT, "truncated", String.valueOf(snapshot.isTruncated()));
        addColumn(put, HBaseSchema.CF_STAT, "fileTypeStats", toJson(snapshot.getFileTypeStats()));
        addColumn(put, HBaseSchema.CF_STAT, "fileSizeBucketStats", toJson(snapshot.getFileSizeBucketStats()));
        addColumn(put, HBaseSchema.CF_STAT, "dataNodeBlockStats", toJson(snapshot.getDataNodeBlockStats()));
        addColumn(put, HBaseSchema.CF_STAT, "capturedAt", Instant.ofEpochMilli(timestamp).toString());
        executePut(HBaseSchema.directoryAnalysisTable(properties.getNamespace()), put);
    }

    @Override
    public void saveLogLevelStat(LogLevelSnapshot snapshot) {
        if (snapshot == null) {
            return;
        }
        long timestamp = snapshot.getCapturedAt() != null
                ? snapshot.getCapturedAt().toEpochMilli()
                : System.currentTimeMillis();
        Put put = new Put(HBaseRowKeys.buildRowKey(snapshot.getPath(), timestamp));
        addColumn(put, HBaseSchema.CF_STAT, "path", snapshot.getPath());
        addColumn(put, HBaseSchema.CF_STAT, "source", snapshot.getSource());
        addColumn(put, HBaseSchema.CF_STAT, "fileSizeBytes", String.valueOf(snapshot.getFileSizeBytes()));
        addColumn(put, HBaseSchema.CF_STAT, "analyzedBytes", String.valueOf(snapshot.getAnalyzedBytes()));
        addColumn(put, HBaseSchema.CF_STAT, "durationMs", String.valueOf(snapshot.getDurationMs()));
        addColumn(put, HBaseSchema.CF_STAT, "levelCounts", toJson(snapshot.getLevelCounts()));
        addColumn(put, HBaseSchema.CF_STAT, "capturedAt", Instant.ofEpochMilli(timestamp).toString());
        executePut(HBaseSchema.logLevelStatTable(properties.getNamespace()), put);
    }

    @Override
    public List<MetadataHistoryEntry> queryFileMetadataHistory(String path, int limit) {
        return queryHistory(HBaseSchema.fileMetadataTable(properties.getNamespace()), path, limit);
    }

    @Override
    public List<MetadataHistoryEntry> queryDirectoryAnalysisHistory(String path, int limit) {
        return queryHistory(HBaseSchema.directoryAnalysisTable(properties.getNamespace()), path, limit);
    }

    @Override
    public List<MetadataHistoryEntry> queryLogLevelHistory(String path, int limit) {
        return queryHistory(HBaseSchema.logLevelStatTable(properties.getNamespace()), path, limit);
    }

    private List<MetadataHistoryEntry> queryHistory(TableName tableName, String path, int limit) {
        if (path == null || path.trim().isEmpty()) {
            throw new HBaseOperationException("HBase history query requires a non-empty path");
        }
        int normalizedLimit = limit <= 0 ? 20 : Math.min(limit, MAX_QUERY_LIMIT);
        List<MetadataHistoryEntry> entries = new ArrayList<>();
        try (Table table = connection.getTable(tableName)) {
            Scan scan = new Scan();
            scan.setRowPrefixFilter(HBaseRowKeys.prefixRowKey(path));
            scan.setFilter(new PageFilter(normalizedLimit));
            scan.setCaching(Math.min(normalizedLimit, 50));
            try (ResultScanner scanner = table.getScanner(scan)) {
                int count = 0;
                for (Result result : scanner) {
                    if (count >= normalizedLimit) {
                        break;
                    }
                    entries.add(toHistoryEntry(result, path));
                    count++;
                }
            }
        } catch (IOException exception) {
            throw new HBaseOperationException("Failed to query HBase table " + tableName.getNameAsString(), exception);
        }
        return entries;
    }

    private MetadataHistoryEntry toHistoryEntry(Result result, String path) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (Cell cell : result.listCells()) {
            String qualifier = Bytes.toString(CellUtil.cloneQualifier(cell));
            String value = Bytes.toString(CellUtil.cloneValue(cell));
            fields.put(qualifier, value);
        }
        long timestamp = HBaseRowKeys.timestampFromRowKey(result.getRow());
        return new MetadataHistoryEntry(Bytes.toString(result.getRow()), path,
                Instant.ofEpochMilli(timestamp), fields);
    }

    private void addColumn(Put put, byte[] family, String qualifier, String value) {
        if (value == null) {
            return;
        }
        put.addColumn(family, Bytes.toBytes(qualifier), Bytes.toBytes(value));
    }

    private void executePut(TableName tableName, Put put) {
        try (Table table = connection.getTable(tableName)) {
            table.put(put);
        } catch (IOException exception) {
            LOG.warn("HBase put failed for table {}: {}", tableName.getNameAsString(), exception.getMessage());
            throw new HBaseOperationException("Failed to write HBase table " + tableName.getNameAsString(), exception);
        }
    }

    private String toJson(Object value) {
        if (value == null) {
            return "";
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            LOG.warn("Failed to serialize HBase column value", exception);
            return "";
        }
    }
}
