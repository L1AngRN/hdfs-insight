package com.hdfsmanager.config;

import org.apache.hadoop.conf.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.io.IOException;

@org.springframework.context.annotation.Configuration
@EnableConfigurationProperties({HadoopProperties.class, YarnProperties.class})
public class HadoopConfig {

    @Bean
    public Configuration hadoopConfiguration(HadoopProperties properties, ResourceLoader resourceLoader) throws IOException {
        Configuration configuration = new Configuration();
        addResourceIfExists(configuration, resourceLoader, properties.getConfigDir(), "core-site.xml");
        addResourceIfExists(configuration, resourceLoader, properties.getConfigDir(), "hdfs-site.xml");
        configuration.set("fs.defaultFS", properties.getDefaultFs());
        configuration.setInt("ipc.client.connect.timeout", properties.getConnectionTimeoutMs());
        configuration.setInt("ipc.client.connect.max.retries", 2);
        configuration.setInt("dfs.client.socket-timeout", properties.getReadTimeoutMs());
        return configuration;
    }

    private void addResourceIfExists(Configuration configuration, ResourceLoader resourceLoader, String configDir, String fileName) throws IOException {
        Resource resource = resourceLoader.getResource(normalizeConfigDir(configDir) + "/" + fileName);
        if (resource.exists()) {
            configuration.addResource(resource.getURL());
        }
    }

    private String normalizeConfigDir(String configDir) {
        return configDir.endsWith("/") ? configDir.substring(0, configDir.length() - 1) : configDir;
    }
}
