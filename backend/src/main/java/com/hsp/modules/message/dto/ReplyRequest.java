package com.hsp.modules.message.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/** 留言回复请求 */
@Data
public class ReplyRequest {

    @NotBlank(message = "请输入回复内容")
    @Size(max = 2000, message = "回复内容不能超过 2000 个字符")
    private String content;

    private List<Attachment> attachments;
}
