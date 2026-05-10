package com.example.hdfsmanager.service.impl;

import com.example.hdfsmanager.config.HadoopProperties;
import com.example.hdfsmanager.service.HdfsFileSystemProvider;
import org.apache.hadoop.conf.Configuration;
import org.apache.hadoop.fs.FileSystem;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;

@Component
public class DefaultHdfsFileSystemProvider implements HdfsFileSystemProvider {

    private final Configuration configuration;
    private final HadoopProperties properties;

    public DefaultHdfsFileSystemProvider(Configuration configuration, HadoopProperties properties) {
        this.configuration = configuration;
        this.properties = properties;
    }

    @Override
    public FileSystem createFileSystem() throws IOException, InterruptedException {
        return FileSystem.newInstance(URI.create(properties.getDefaultFs()), configuration, properties.getUser());
    }
}
