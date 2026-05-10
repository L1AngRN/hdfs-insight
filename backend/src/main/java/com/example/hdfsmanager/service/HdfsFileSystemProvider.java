package com.example.hdfsmanager.service;

import org.apache.hadoop.fs.FileSystem;

import java.io.IOException;

public interface HdfsFileSystemProvider {

    FileSystem createFileSystem() throws IOException, InterruptedException;
}
