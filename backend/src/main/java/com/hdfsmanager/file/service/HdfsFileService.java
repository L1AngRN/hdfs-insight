package com.hdfsmanager.file.service;

import com.hdfsmanager.file.dto.AppendFileRequest;
import com.hdfsmanager.file.dto.FileOperationResult;
import com.hdfsmanager.file.dto.MoveFileRequest;
import com.hdfsmanager.file.dto.RenameFileRequest;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;

public interface HdfsFileService {

    FileOperationResult mkdir(String path);

    FileOperationResult upload(MultipartFile file, String targetDirectory, boolean overwrite);

    void download(String path, OutputStream outputStream);

    FileOperationResult delete(String path, boolean recursive);

    FileOperationResult rename(RenameFileRequest request);

    FileOperationResult move(MoveFileRequest request);

    FileOperationResult overwrite(MultipartFile file, String targetPath);

    FileOperationResult append(AppendFileRequest request);
}