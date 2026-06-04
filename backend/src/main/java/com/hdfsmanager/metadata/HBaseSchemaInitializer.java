package com.hdfsmanager.metadata;

import com.hdfsmanager.config.HBaseProperties;
import org.apache.hadoop.hbase.HColumnDescriptor;
import org.apache.hadoop.hbase.HTableDescriptor;
import org.apache.hadoop.hbase.NamespaceDescriptor;
import org.apache.hadoop.hbase.NamespaceNotFoundException;
import org.apache.hadoop.hbase.TableName;
import org.apache.hadoop.hbase.client.Admin;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.io.compress.Compression;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
@ConditionalOnBean(Connection.class)
@ConditionalOnProperty(prefix = "hbase", name = "enabled", havingValue = "true", matchIfMissing = true)
public class HBaseSchemaInitializer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(HBaseSchemaInitializer.class);

    private final Connection connection;
    private final HBaseProperties properties;

    public HBaseSchemaInitializer(Connection connection, HBaseProperties properties) {
        this.connection = connection;
        this.properties = properties;
    }

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        try (Admin admin = connection.getAdmin()) {
            ensureNamespace(admin, properties.getNamespace());
            ensureTable(admin, HBaseSchema.fileMetadataTable(properties.getNamespace()),
                    new byte[][]{HBaseSchema.CF_INFO, HBaseSchema.CF_BLOCK});
            ensureTable(admin, HBaseSchema.logLevelStatTable(properties.getNamespace()),
                    new byte[][]{HBaseSchema.CF_STAT});
            ensureTable(admin, HBaseSchema.benchmarkResultTable(properties.getNamespace()),
                    new byte[][]{HBaseSchema.CF_INFO, HBaseSchema.CF_SINGLE,
                            HBaseSchema.CF_SPARK, HBaseSchema.CF_STAT});
        } catch (IOException exception) {
            LOG.warn("HBase schema initialization skipped: {}", exception.getMessage());
        }
    }

    private void ensureNamespace(Admin admin, String namespace) throws IOException {
        try {
            admin.getNamespaceDescriptor(namespace);
        } catch (NamespaceNotFoundException notFound) {
            admin.createNamespace(NamespaceDescriptor.create(namespace).build());
            LOG.info("HBase namespace created: {}", namespace);
        }
    }

    private void ensureTable(Admin admin, TableName tableName, byte[][] families) throws IOException {
        if (admin.tableExists(tableName)) {
            return;
        }
        HTableDescriptor descriptor = new HTableDescriptor(tableName);
        for (byte[] family : families) {
            HColumnDescriptor columnDescriptor = new HColumnDescriptor(family);
            columnDescriptor.setCompressionType(Compression.Algorithm.NONE);
            columnDescriptor.setMaxVersions(3);
            descriptor.addFamily(columnDescriptor);
        }
        admin.createTable(descriptor, hexPrefixSplits());
        LOG.info("HBase table created: {}", tableName.getNameAsString());
    }

    private byte[][] hexPrefixSplits() {
        char[] hex = "0123456789abcdef".toCharArray();
        byte[][] splits = new byte[hex.length - 1][];
        for (int i = 0; i < hex.length - 1; i++) {
            splits[i] = new byte[]{(byte) hex[i + 1]};
        }
        return splits;
    }
}
