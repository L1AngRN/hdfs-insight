package com.hdfsmanager.infrastructure.hdfs;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.config.HadoopProperties;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;

@Component
public class DefaultHdfsFileSystemProvider implements HdfsFileSystemProvider {

    private final Configuration configuration;
    private final HadoopProperties properties;

    public DefaultHdfsFileSystemProvider(@Qualifier("hadoopConfiguration") Configuration configuration,
                                         HadoopProperties properties) {
        this.configuration = configuration;
        this.properties = properties;
    }

    @Override
    public FileSystem createFileSystem() throws IOException, InterruptedException {
        try {
            return FileSystem.newInstance(URI.create(properties.getDefaultFs()), configuration, properties.getUser());
        } catch (RuntimeException exception) {
            throw new HdfsOperationException("HDFS 客户端初始化失败：当前 Java 24 与 Hadoop 3.3.6 不兼容，请使用 JDK 8/11/17，并确认 HADOOP_HOME 和 HDFS 地址配置。", exception);
        }
    }
}
