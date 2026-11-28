package com.hsp.modules.message.vo;

import com.hsp.common.model.Attachment;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 留言回复 */
@Data
public class ReplyVO {

    private Long id;
    private Long threadId;
    private Long senderId;
    private String senderName;
    /** PARENT / TEACHER */
    private String senderRole;
    private String content;
    private List<Attachment> attachments;
    private LocalDateTime createdTime;
    /** 是否为当前用户发送 */
    private Boolean mine;
}
