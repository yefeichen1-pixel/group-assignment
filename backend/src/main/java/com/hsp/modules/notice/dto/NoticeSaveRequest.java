package com.hsp.modules.notice.dto;

import com.hsp.common.model.Attachment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 新增 / 修改通知请求 */
@Data
public class NoticeSaveRequest {

    private Long id;

    @NotBlank(message = "请输入通知标题")
    @Size(max = 200, message = "标题不能超过 200 个字符")
    private String title;

    @NotBlank(message = "请输入通知内容")
    @Size(max = 20000, message = "通知正文不能超过 20000 个字符")
    private String content;

    /** SCHOOL/GRADE/CLASS/ACTIVITY/URGENT */
    @NotBlank(message = "请选择通知类型")
    private String noticeType;

    /** ALL/GRADE/CLASS */
    @NotBlank(message = "请选择发布范围")
    private String scopeType;

    /** scopeType=GRADE 时必填 */
    private String targetGrade;

    /** scopeType=CLASS 时必填 */
    private Long targetClassId;

    private List<Attachment> attachments;

    /** 是否置顶 */
    private Boolean isTop;

    /** true：保存并发布；false/ null：保存为草稿 */
    private Boolean publish;
}
