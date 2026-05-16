package com.hdfsmanager.file.controller;

import com.hdfsmanager.common.api.ApiResponse;
import com.hdfsmanager.file.dto.AppendFileRequest;
import com.hdfsmanager.file.dto.FileOperationResult;
import com.hdfsmanager.file.dto.MoveFileRequest;
import com.hdfsmanager.file.dto.RenameFileRequest;
import com.hdfsmanager.file.service.HdfsFileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.hadoop.fs.Path;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

@RestController
@RequestMapping("/files")
@Tag(name = "HDFS File", description = "HDFS file operation APIs backed by Hadoop Java FileSystem")
public class HdfsFileController {

    private final HdfsFileService hdfsFileService;

    public HdfsFileController(HdfsFileService hdfsFileService) {
        this.hdfsFileService = hdfsFileService;
    }

    @PostMapping("/mkdir")
    @Operation(summary = "Create HDFS directory")
    public ApiResponse<FileOperationResult> mkdir(@RequestParam String path) {
        return ApiResponse.ok(hdfsFileService.mkdir(path));
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload local file to HDFS")
    public ApiResponse<FileOperationResult> upload(@RequestParam MultipartFile file,
                                                   @RequestParam String targetDirectory,
                                                   @RequestParam(defaultValue = "false") boolean overwrite) {
        return ApiResponse.ok(hdfsFileService.upload(file, targetDirectory, overwrite));
    }

    @GetMapping("/download")
    @Operation(summary = "Download HDFS file")
    public org.springframework.http.ResponseEntity<StreamingResponseBody> download(@RequestParam String path) {
        StreamingResponseBody responseBody = outputStream -> hdfsFileService.download(path, outputStream);
        String fileName = new Path(path).getName();
        return org.springframework.http.ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(fileName)
                        .build()
                        .toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(responseBody);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "Delete HDFS file or directory")
    public ApiResponse<FileOperationResult> delete(@RequestParam String path,
                                                   @RequestParam(defaultValue = "false") boolean recursive) {
        return ApiResponse.ok(hdfsFileService.delete(path, recursive));
    }

    @PutMapping("/rename")
    @Operation(summary = "Rename HDFS file or directory")
    public ApiResponse<FileOperationResult> rename(@RequestBody RenameFileRequest request) {
        return ApiResponse.ok(hdfsFileService.rename(request));
    }

    @PutMapping("/move")
    @Operation(summary = "Move HDFS file or directory")
    public ApiResponse<FileOperationResult> move(@RequestBody MoveFileRequest request) {
        return ApiResponse.ok(hdfsFileService.move(request));
    }

    @PostMapping(value = "/overwrite", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Overwrite HDFS file content")
    public ApiResponse<FileOperationResult> overwrite(@RequestParam MultipartFile file,
                                                      @RequestParam String targetPath) {
        return ApiResponse.ok(hdfsFileService.overwrite(file, targetPath));
    }

    @PostMapping("/append")
    @Operation(summary = "Append text content to HDFS file")
    public ApiResponse<FileOperationResult> append(@RequestBody AppendFileRequest request) {
        return ApiResponse.ok(hdfsFileService.append(request));
    }
}