package com.hsp.system.controller;

import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.model.Attachment;
import com.hsp.system.service.FileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传
 */
@Tag(name = "03-文件上传")
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private final FileService fileService;

    @Operation(summary = "上传附件，返回 name / url / size")
    @OpLog(module = "文件管理", value = "上传附件")
    @PostMapping("/upload")
    public Result<Attachment> upload(@RequestParam("file") MultipartFile file) {
        return Result.ok(fileService.store(file));
    }
}
