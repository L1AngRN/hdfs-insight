package com.hdfsmanager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "hbase")
public class HBaseProperties {

    private boolean enabled = true;

    @NotBlank
    private String zookeeperQuorum;

    private int zookeeperPort = 2181;

    @NotBlank
    private String zookeeperZnode = "/hbase";

    @NotBlank
    private String namespace = "hdfs_meta";

    private int rpcTimeoutMs = 30000;

    private int clientOperationTimeoutMs = 30000;

    private int clientScannerTimeoutMs = 60000;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getZookeeperQuorum() {
        return zookeeperQuorum;
    }

    public void setZookeeperQuorum(String zookeeperQuorum) {
        this.zookeeperQuorum = zookeeperQuorum;
    }

    public int getZookeeperPort() {
        return zookeeperPort;
    }

    public void setZookeeperPort(int zookeeperPort) {
        this.zookeeperPort = zookeeperPort;
    }

    public String getZookeeperZnode() {
        return zookeeperZnode;
    }

    public void setZookeeperZnode(String zookeeperZnode) {
        this.zookeeperZnode = zookeeperZnode;
    }

    public String getNamespace() {
        return namespace;
    }

    public void setNamespace(String namespace) {
        this.namespace = namespace;
    }

    public int getRpcTimeoutMs() {
        return rpcTimeoutMs;
    }

    public void setRpcTimeoutMs(int rpcTimeoutMs) {
        this.rpcTimeoutMs = rpcTimeoutMs;
    }

    public int getClientOperationTimeoutMs() {
        return clientOperationTimeoutMs;
    }

    public void setClientOperationTimeoutMs(int clientOperationTimeoutMs) {
        this.clientOperationTimeoutMs = clientOperationTimeoutMs;
    }

    public int getClientScannerTimeoutMs() {
        return clientScannerTimeoutMs;
    }

    public void setClientScannerTimeoutMs(int clientScannerTimeoutMs) {
        this.clientScannerTimeoutMs = clientScannerTimeoutMs;
    }
}
