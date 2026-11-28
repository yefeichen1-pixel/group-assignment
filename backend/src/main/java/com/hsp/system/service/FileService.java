package com.hsp.system.service;

import com.hsp.common.BusinessException;
import com.hsp.common.model.Attachment;
import com.hsp.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 文件上传服务：附件统一保存到 hsp.upload-dir 目录下的 yyyyMM 子目录，访问路径为 /upload/yyyyMM/xxx
 */
@Service
@RequiredArgsConstructor
public class FileService {

    /** 允许上传的文件类型 */
    private static final Set<String> ALLOWED_EXT = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp",      // 图片
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt",  // 文档
            "zip", "rar", "7z",                              // 压缩包
            "mp3", "wav", "m4a", "mp4"                       // 音视频
    );

    private final AppProperties props;

    public Attachment store(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BusinessException.param("请选择要上传的文件");
        }
        String original = baseName(file.getOriginalFilename());
        String ext = StringUtils.getFilenameExtension(original);
        ext = ext == null ? "" : ext.toLowerCase(Locale.ROOT);
        if (!isAllowedExtension(ext)) {
            throw BusinessException.param("不支持的文件类型：." + ext + "，允许上传：" + String.join("、", ALLOWED_EXT));
        }
        String month = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        try {
            Path dir = props.uploadPath().resolve(month);
            Files.createDirectories(dir);
            String storedName = UUID.randomUUID().toString().replace("-", "").substring(0, 16) + "." + ext;
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, dir.resolve(storedName), StandardCopyOption.REPLACE_EXISTING);
            }
            String url = "/upload/" + month + "/" + storedName;
            return new Attachment(original, url, file.getSize());
        } catch (IOException e) {
            throw new BusinessException("文件保存失败，请稍后重试");
        }
    }

    /** 判断扩展名是否允许上传（忽略大小写与前置的点） */
    static boolean isAllowedExtension(String ext) {
        if (ext == null) {
            return false;
        }
        String value = ext.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith(".")) {
            value = value.substring(1);
        }
        return !value.isEmpty() && ALLOWED_EXT.contains(value);
    }

    /** 只保留文件名部分，去掉任何路径（防止路径穿越） */
    static String baseName(String name) {
        if (name == null) {
            return "file";
        }
        String normalized = name.replace('\\', '/');
        String base = normalized.substring(normalized.lastIndexOf('/') + 1).trim();
        return base.isBlank() ? "file" : base;
    }
}
