package com.hdfsmanager.config;

import org.apache.hadoop.hbase.HBaseConfiguration;
import org.apache.hadoop.hbase.client.Connection;
import org.apache.hadoop.hbase.client.ConnectionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import javax.annotation.PreDestroy;
import java.io.IOException;

@org.springframework.context.annotation.Configuration
@EnableConfigurationProperties(HBaseProperties.class)
@ConditionalOnProperty(prefix = "hbase", name = "enabled", havingValue = "true", matchIfMissing = true)
public class HBaseConfig {

    private static final Logger LOG = LoggerFactory.getLogger(HBaseConfig.class);

    private Connection connection;

    @Bean
    public org.apache.hadoop.conf.Configuration hbaseConfiguration(HBaseProperties properties) {
        org.apache.hadoop.conf.Configuration configuration = HBaseConfiguration.create();
        configuration.set("hbase.zookeeper.quorum", properties.getZookeeperQuorum());
        configuration.set("hbase.zookeeper.property.clientPort", String.valueOf(properties.getZookeeperPort()));
        configuration.set("zookeeper.znode.parent", properties.getZookeeperZnode());
        configuration.setInt("hbase.rpc.timeout", properties.getRpcTimeoutMs());
        configuration.setInt("hbase.client.operation.timeout", properties.getClientOperationTimeoutMs());
        configuration.setInt("hbase.client.scanner.timeout.period", properties.getClientScannerTimeoutMs());
        return configuration;
    }

    @Bean
    public Connection hbaseConnection(org.apache.hadoop.conf.Configuration hbaseConfiguration) throws IOException {
        this.connection = ConnectionFactory.createConnection(hbaseConfiguration);
        LOG.info("HBase connection initialized: zk={}", hbaseConfiguration.get("hbase.zookeeper.quorum"));
        return this.connection;
    }

    @PreDestroy
    public void close() {
        if (connection != null && !connection.isClosed()) {
            try {
                connection.close();
                LOG.info("HBase connection closed");
            } catch (IOException exception) {
                LOG.warn("Failed to close HBase connection", exception);
            }
        }
    }
}
