package com.hsp.modules.notice.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 通知信息 */
@Data
public class NoticeVO {

    private Long id;
    private String title;
    private String content;
    private String noticeType;
    private String scopeType;
    private String targetGrade;
    private Long targetClassId;
    private String targetClassName;
    private Long publisherId;
    private String publisherName;
    private LocalDateTime publishTime;
    private Integer isTop;
    private String status;
    private List<Attachment> attachments;
    /** 当前用户是否已读（收件箱中返回） */
    private Boolean read;
    /** 已读人数 / 应读人数（发布者可见） */
    private Long readCount;
    private Long recipientCount;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
}
