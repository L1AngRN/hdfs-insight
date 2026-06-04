package com.hdfsmanager.file.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.file.dto.AppendFileRequest;
import com.hdfsmanager.file.dto.FileOperationResult;
import com.hdfsmanager.file.dto.MoveFileRequest;
import com.hdfsmanager.file.dto.RenameFileRequest;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import org.apache.hadoop.fs.FSDataInputStream;
import org.apache.hadoop.fs.FSDataOutputStream;
import org.apache.hadoop.fs.FSInputStream;
import org.apache.hadoop.fs.FileSystem;
import org.apache.hadoop.fs.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class HdfsFileServiceTest {

    private HdfsFileSystemProvider fileSystemProvider;
    private FileSystem fileSystem;
    private HdfsFileService hdfsFileService;

    @BeforeEach
    void setUp() throws Exception {
        fileSystemProvider = mock(HdfsFileSystemProvider.class);
        fileSystem = mock(FileSystem.class);
        when(fileSystemProvider.createFileSystem()).thenReturn(fileSystem);
        hdfsFileService = new HdfsFileServiceImpl(fileSystemProvider);
    }

    @Test
    void mkdirShouldCreateHdfsDirectory() throws Exception {
        Path directory = new Path("/course/logs/zookeeper");
        when(fileSystem.mkdirs(directory)).thenReturn(true);

        FileOperationResult result = hdfsFileService.mkdir("/course/logs/zookeeper");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("MKDIR");
        assertThat(result.getTargetPath()).isEqualTo("/course/logs/zookeeper");
        verify(fileSystem).mkdirs(directory);
    }

    @Test
    void uploadShouldWriteMultipartFileToTargetPath() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "Zookeeper.log", "text/plain", "hello hdfs".getBytes());
        ByteArrayOutputStream writtenContent = new ByteArrayOutputStream();
        FSDataOutputStream outputStream = new FSDataOutputStream(writtenContent, null);

        when(fileSystem.exists(new Path("/course/logs/zookeeper/Zookeeper.log"))).thenReturn(false);
        when(fileSystem.create(new Path("/course/logs/zookeeper/Zookeeper.log"), false)).thenReturn(outputStream);

        FileOperationResult result = hdfsFileService.upload(file, "/course/logs/zookeeper", false);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("UPLOAD");
        assertThat(result.getTargetPath()).isEqualTo("/course/logs/zookeeper/Zookeeper.log");
        assertThat(writtenContent.toString()).isEqualTo("hello hdfs");
    }

    @Test
    void uploadShouldRejectExistingFileWhenOverwriteDisabled() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "Zookeeper.log", "text/plain", "hello".getBytes());
        when(fileSystem.exists(new Path("/course/logs/Zookeeper.log"))).thenReturn(true);

        assertThatThrownBy(() -> hdfsFileService.upload(file, "/course/logs", false))
                .isInstanceOf(HdfsOperationException.class)
                .hasMessage("HDFS target path already exists: /course/logs/Zookeeper.log");
    }

    @Test
    void deleteShouldRejectRootPath() {
        assertThatThrownBy(() -> hdfsFileService.delete("/", true))
                .isInstanceOf(HdfsOperationException.class)
                .hasMessage("Refusing to delete HDFS root path");
    }

    @Test
    void renameShouldMovePathWithinSameParentDirectory() throws Exception {
        when(fileSystem.exists(new Path("/course/logs/zookeeper.log"))).thenReturn(true);
        when(fileSystem.exists(new Path("/course/logs/zookeeper-2015.log"))).thenReturn(false);
        when(fileSystem.rename(new Path("/course/logs/zookeeper.log"), new Path("/course/logs/zookeeper-2015.log"))).thenReturn(true);

        RenameFileRequest request = new RenameFileRequest("/course/logs/zookeeper.log", "zookeeper-2015.log");

        FileOperationResult result = hdfsFileService.rename(request);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("RENAME");
        assertThat(result.getSourcePath()).isEqualTo("/course/logs/zookeeper.log");
        assertThat(result.getTargetPath()).isEqualTo("/course/logs/zookeeper-2015.log");
    }

    @Test
    void moveShouldRenamePathToTargetPath() throws Exception {
        when(fileSystem.exists(new Path("/course/logs/zookeeper-2015.log"))).thenReturn(true);
        when(fileSystem.exists(new Path("/course/archive/zookeeper-2015.log"))).thenReturn(false);
        when(fileSystem.rename(new Path("/course/logs/zookeeper-2015.log"), new Path("/course/archive/zookeeper-2015.log"))).thenReturn(true);

        MoveFileRequest request = new MoveFileRequest("/course/logs/zookeeper-2015.log", "/course/archive/zookeeper-2015.log");

        FileOperationResult result = hdfsFileService.move(request);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("MOVE");
        assertThat(result.getTargetPath()).isEqualTo("/course/archive/zookeeper-2015.log");
    }

    @Test
    void overwriteShouldDeleteOriginalFileAndUploadReplacement() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "replacement.log", "text/plain", "new content".getBytes());
        ByteArrayOutputStream writtenContent = new ByteArrayOutputStream();
        Path targetPath = new Path("/course/archive/zookeeper-2015.log");

        when(fileSystem.exists(targetPath)).thenReturn(true);
        when(fileSystem.isFile(targetPath)).thenReturn(true);
        when(fileSystem.delete(targetPath, false)).thenReturn(true);
        when(fileSystem.create(targetPath, false)).thenReturn(new FSDataOutputStream(writtenContent, null));

        FileOperationResult result = hdfsFileService.overwrite(file, "/course/archive/zookeeper-2015.log");

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("OVERWRITE");
        assertThat(result.getSourcePath()).isEqualTo("/course/archive/zookeeper-2015.log");
        assertThat(result.getTargetPath()).isEqualTo("/course/archive/zookeeper-2015.log");
        assertThat(writtenContent.toString()).isEqualTo("new content");
        verify(fileSystem).delete(targetPath, false);
    }

    @Test
    void appendShouldUseHdfsAppendStream() throws Exception {
        ByteArrayOutputStream writtenContent = new ByteArrayOutputStream();
        when(fileSystem.exists(new Path("/course/archive/zookeeper-2015.log"))).thenReturn(true);
        when(fileSystem.append(new Path("/course/archive/zookeeper-2015.log"))).thenReturn(new FSDataOutputStream(writtenContent, null));

        FileOperationResult result = hdfsFileService.append(new AppendFileRequest("/course/archive/zookeeper-2015.log", "\nappend line"));

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getOperation()).isEqualTo("APPEND");
        assertThat(writtenContent.toString()).isEqualTo("\nappend line");
    }

    @Test
    void downloadShouldStreamHdfsFileContent() throws Exception {
        when(fileSystem.exists(new Path("/course/archive/zookeeper-2015.log"))).thenReturn(true);
        when(fileSystem.isFile(new Path("/course/archive/zookeeper-2015.log"))).thenReturn(true);
        when(fileSystem.open(new Path("/course/archive/zookeeper-2015.log")))
                .thenReturn(new FSDataInputStream(new ByteArrayFsInputStream("downloaded".getBytes())));

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        hdfsFileService.download("/course/archive/zookeeper-2015.log", outputStream);

        assertThat(outputStream.toString()).isEqualTo("downloaded");
    }

    private static class ByteArrayFsInputStream extends FSInputStream {

        private final ByteArrayInputStream delegate;

        ByteArrayFsInputStream(byte[] content) {
            this.delegate = new ByteArrayInputStream(content);
        }

        @Override
        public void seek(long desired) {
            delegate.reset();
            delegate.skip(desired);
        }

        @Override
        public long getPos() {
            return 0;
        }

        @Override
        public boolean seekToNewSource(long targetPos) {
            return false;
        }

        @Override
        public int read() {
            return delegate.read();
        }

        @Override
        public int read(byte[] bytes, int offset, int length) {
            return delegate.read(bytes, offset, length);
        }

        @Override
        public void close() throws IOException {
            delegate.close();
        }
    }
}
