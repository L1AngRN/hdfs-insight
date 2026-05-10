package com.hdfsmanager.infrastructure.hdfs;

import org.apache.hadoop.fs.FileSystem;

import java.io.IOException;

public interface HdfsFileSystemProvider {

    FileSystem createFileSystem() throws IOException, InterruptedException;
}
