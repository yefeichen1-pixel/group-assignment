package com.hsp.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 附件信息（业务表中的 attachments 字段以 JSON 数组字符串保存）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Attachment {

    /** 原始文件名 */
    private String name;
    /** 访问路径，如 /upload/202611/xxx.pdf */
    private String url;
    /** 文件大小（字节） */
    private Long size;
}
