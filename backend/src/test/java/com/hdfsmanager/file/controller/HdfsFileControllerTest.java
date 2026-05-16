package com.hdfsmanager.file.controller;

import com.hdfsmanager.common.error.GlobalExceptionHandler;
import com.hdfsmanager.file.dto.AppendFileRequest;
import com.hdfsmanager.file.dto.FileOperationResult;
import com.hdfsmanager.file.dto.MoveFileRequest;
import com.hdfsmanager.file.dto.RenameFileRequest;
import com.hdfsmanager.file.service.HdfsFileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.io.OutputStream;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HdfsFileController.class)
@Import(GlobalExceptionHandler.class)
class HdfsFileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private HdfsFileService hdfsFileService;

    @Test
    void uploadShouldReturnOperationResult() throws Exception {
        when(hdfsFileService.upload(any(), eq("/course/logs/zookeeper"), eq(false)))
                .thenReturn(FileOperationResult.success("UPLOAD", null, "/course/logs/zookeeper/Zookeeper.log", "Uploaded file to HDFS"));

        mockMvc.perform(multipart("/files/upload")
                        .file("file", "hello".getBytes())
                        .param("targetDirectory", "/course/logs/zookeeper")
                        .param("overwrite", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.operation").value("UPLOAD"))
                .andExpect(jsonPath("$.data.targetPath").value("/course/logs/zookeeper/Zookeeper.log"));
    }

    @Test
    void mkdirShouldReturnOperationResult() throws Exception {
        when(hdfsFileService.mkdir("/course/logs/zookeeper"))
                .thenReturn(FileOperationResult.success("MKDIR", null, "/course/logs/zookeeper", "Created HDFS directory"));

        mockMvc.perform(post("/files/mkdir")
                        .param("path", "/course/logs/zookeeper"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operation").value("MKDIR"));
    }

    @Test
    void downloadShouldStreamFileWithAttachmentHeader() throws Exception {
        doAnswer(invocation -> {
            OutputStream outputStream = invocation.getArgument(1);
            outputStream.write("downloaded".getBytes());
            return null;
        }).when(hdfsFileService).download(eq("/course/archive/zookeeper-2015.log"), any(OutputStream.class));

        mockMvc.perform(get("/files/download")
                        .param("path", "/course/archive/zookeeper-2015.log"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"zookeeper-2015.log\""))
                .andExpect(content().bytes("downloaded".getBytes()));
    }

    @Test
    void deleteShouldReturnOperationResult() throws Exception {
        when(hdfsFileService.delete("/course/archive/zookeeper-2015.log", false))
                .thenReturn(FileOperationResult.success("DELETE", "/course/archive/zookeeper-2015.log", null, "Deleted HDFS path"));

        mockMvc.perform(delete("/files/delete")
                        .param("path", "/course/archive/zookeeper-2015.log")
                        .param("recursive", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operation").value("DELETE"));
    }

    @Test
    void renameShouldReturnOperationResult() throws Exception {
        RenameFileRequest request = new RenameFileRequest("/course/logs/zookeeper.log", "zookeeper-2015.log");
        when(hdfsFileService.rename(any(RenameFileRequest.class)))
                .thenReturn(FileOperationResult.success("RENAME", request.getSourcePath(), "/course/logs/zookeeper-2015.log", "Renamed HDFS path"));

        mockMvc.perform(put("/files/rename")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourcePath\":\"/course/logs/zookeeper.log\",\"newName\":\"zookeeper-2015.log\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operation").value("RENAME"))
                .andExpect(jsonPath("$.data.targetPath").value("/course/logs/zookeeper-2015.log"));
    }

    @Test
    void moveShouldReturnOperationResult() throws Exception {
        when(hdfsFileService.move(any(MoveFileRequest.class)))
                .thenReturn(FileOperationResult.success("MOVE", "/course/logs/zookeeper-2015.log", "/course/archive/zookeeper-2015.log", "Moved HDFS path"));

        mockMvc.perform(put("/files/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sourcePath\":\"/course/logs/zookeeper-2015.log\",\"targetPath\":\"/course/archive/zookeeper-2015.log\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operation").value("MOVE"));
    }

    @Test
    void appendShouldReturnOperationResult() throws Exception {
        when(hdfsFileService.append(any(AppendFileRequest.class)))
                .thenReturn(FileOperationResult.success("APPEND", null, "/course/archive/zookeeper-2015.log", "Appended content to HDFS file"));

        mockMvc.perform(post("/files/append")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"path\":\"/course/archive/zookeeper-2015.log\",\"content\":\"append line\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.operation").value("APPEND"));
    }
}
