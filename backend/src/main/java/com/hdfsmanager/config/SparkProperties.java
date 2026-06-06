package com.hdfsmanager.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "spark")
public class SparkProperties {

    private boolean enabled = true;

    @NotBlank
    private String sparkHome;

    @NotBlank
    private String hadoopConfDir;

    @NotBlank
    private String master = "yarn";

    @NotBlank
    private String deployMode = "cluster";

    @NotBlank
    private String jobJar;

    @NotBlank
    private String logLevelJobClass = "com.hdfsmanager.spark.LogLevelAnalysisJob";

    private String defaultOutputDir = "/course/spark-output/loglevel";

    private int numExecutors = 2;

    private String executorMemory = "1g";

    private int executorCores = 2;

    private String driverMemory = "1g";

    private String executorMemoryOverhead = "128m";

    private String driverMemoryOverhead = "128m";

    private int yarnMaxAppAttempts = 1;

    private String yarnArchive;

    private String yarnRestUrl = "http://localhost:8088";

    private long jobTimeoutMs = 10L * 60L * 1000L;

    private long benchmarkMaxBytes = 1L * 1024L * 1024L;

    private boolean requireYarnHealthy = true;

    private int maxRunningApplications = 0;

    private long yarnNodeStaleMs = 180_000L;

    private long processDestroyGraceMs = 5000L;

    private boolean killYarnOnTimeout = true;

    private int executorThreads = 2;

    @NotBlank
    private String submitMode = "local";

    private Remote remote = new Remote();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getSparkHome() {
        return sparkHome;
    }

    public void setSparkHome(String sparkHome) {
        this.sparkHome = sparkHome;
    }

    public String getHadoopConfDir() {
        return hadoopConfDir;
    }

    public void setHadoopConfDir(String hadoopConfDir) {
        this.hadoopConfDir = hadoopConfDir;
    }

    public String getMaster() {
        return master;
    }

    public void setMaster(String master) {
        this.master = master;
    }

    public String getDeployMode() {
        return deployMode;
    }

    public void setDeployMode(String deployMode) {
        this.deployMode = deployMode;
    }

    public String getJobJar() {
        return jobJar;
    }

    public void setJobJar(String jobJar) {
        this.jobJar = jobJar;
    }

    public String getLogLevelJobClass() {
        return logLevelJobClass;
    }

    public void setLogLevelJobClass(String logLevelJobClass) {
        this.logLevelJobClass = logLevelJobClass;
    }

    public String getDefaultOutputDir() {
        return defaultOutputDir;
    }

    public void setDefaultOutputDir(String defaultOutputDir) {
        this.defaultOutputDir = defaultOutputDir;
    }

    public int getNumExecutors() {
        return numExecutors;
    }

    public void setNumExecutors(int numExecutors) {
        this.numExecutors = numExecutors;
    }

    public String getExecutorMemory() {
        return executorMemory;
    }

    public void setExecutorMemory(String executorMemory) {
        this.executorMemory = executorMemory;
    }

    public int getExecutorCores() {
        return executorCores;
    }

    public void setExecutorCores(int executorCores) {
        this.executorCores = executorCores;
    }

    public String getDriverMemory() {
        return driverMemory;
    }

    public void setDriverMemory(String driverMemory) {
        this.driverMemory = driverMemory;
    }

    public String getExecutorMemoryOverhead() {
        return executorMemoryOverhead;
    }

    public void setExecutorMemoryOverhead(String executorMemoryOverhead) {
        this.executorMemoryOverhead = executorMemoryOverhead;
    }

    public String getDriverMemoryOverhead() {
        return driverMemoryOverhead;
    }

    public void setDriverMemoryOverhead(String driverMemoryOverhead) {
        this.driverMemoryOverhead = driverMemoryOverhead;
    }

    public int getYarnMaxAppAttempts() {
        return yarnMaxAppAttempts;
    }

    public void setYarnMaxAppAttempts(int yarnMaxAppAttempts) {
        this.yarnMaxAppAttempts = yarnMaxAppAttempts;
    }

    public String getYarnArchive() {
        return yarnArchive;
    }

    public void setYarnArchive(String yarnArchive) {
        this.yarnArchive = yarnArchive;
    }

    public String getYarnRestUrl() {
        return yarnRestUrl;
    }

    public void setYarnRestUrl(String yarnRestUrl) {
        this.yarnRestUrl = yarnRestUrl;
    }

    public long getJobTimeoutMs() {
        return jobTimeoutMs;
    }

    public void setJobTimeoutMs(long jobTimeoutMs) {
        this.jobTimeoutMs = jobTimeoutMs;
    }

    public long getBenchmarkMaxBytes() {
        return benchmarkMaxBytes;
    }

    public void setBenchmarkMaxBytes(long benchmarkMaxBytes) {
        this.benchmarkMaxBytes = benchmarkMaxBytes;
    }

    public boolean isRequireYarnHealthy() {
        return requireYarnHealthy;
    }

    public void setRequireYarnHealthy(boolean requireYarnHealthy) {
        this.requireYarnHealthy = requireYarnHealthy;
    }

    public int getMaxRunningApplications() {
        return maxRunningApplications;
    }

    public void setMaxRunningApplications(int maxRunningApplications) {
        this.maxRunningApplications = maxRunningApplications;
    }

    public long getYarnNodeStaleMs() {
        return yarnNodeStaleMs;
    }

    public void setYarnNodeStaleMs(long yarnNodeStaleMs) {
        this.yarnNodeStaleMs = yarnNodeStaleMs;
    }

    public long getProcessDestroyGraceMs() {
        return processDestroyGraceMs;
    }

    public void setProcessDestroyGraceMs(long processDestroyGraceMs) {
        this.processDestroyGraceMs = processDestroyGraceMs;
    }

    public boolean isKillYarnOnTimeout() {
        return killYarnOnTimeout;
    }

    public void setKillYarnOnTimeout(boolean killYarnOnTimeout) {
        this.killYarnOnTimeout = killYarnOnTimeout;
    }

    public int getExecutorThreads() {
        return executorThreads;
    }

    public void setExecutorThreads(int executorThreads) {
        this.executorThreads = executorThreads;
    }

    public String getSubmitMode() {
        return submitMode;
    }

    public void setSubmitMode(String submitMode) {
        this.submitMode = submitMode;
    }

    public Remote getRemote() {
        return remote;
    }

    public void setRemote(Remote remote) {
        this.remote = remote;
    }

    public static class Remote {

        private String host;

        private int port = 22;

        private String user;

        private String privateKeyPath;

        private int connectTimeoutMs = 10000;

        private boolean strictHostKeyChecking = false;

        private String runAsUser;

        public String getHost() {
            return host;
        }

        public void setHost(String host) {
            this.host = host;
        }

        public int getPort() {
            return port;
        }

        public void setPort(int port) {
            this.port = port;
        }

        public String getUser() {
            return user;
        }

        public void setUser(String user) {
            this.user = user;
        }

        public String getPrivateKeyPath() {
            return privateKeyPath;
        }

        public void setPrivateKeyPath(String privateKeyPath) {
            this.privateKeyPath = privateKeyPath;
        }

        public int getConnectTimeoutMs() {
            return connectTimeoutMs;
        }

        public void setConnectTimeoutMs(int connectTimeoutMs) {
            this.connectTimeoutMs = connectTimeoutMs;
        }

        public boolean isStrictHostKeyChecking() {
            return strictHostKeyChecking;
        }

        public void setStrictHostKeyChecking(boolean strictHostKeyChecking) {
            this.strictHostKeyChecking = strictHostKeyChecking;
        }

        public String getRunAsUser() {
            return runAsUser;
        }

        public void setRunAsUser(String runAsUser) {
            this.runAsUser = runAsUser;
        }
    }
}
