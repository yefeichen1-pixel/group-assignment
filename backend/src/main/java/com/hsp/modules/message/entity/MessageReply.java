package com.hsp.modules.message.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.CreateOnlyEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 互动留言回复
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("message_reply")
public class MessageReply extends CreateOnlyEntity {

    private Long threadId;
    private Long senderId;
    /** PARENT / TEACHER */
    private String senderRole;
    private String content;
    /** 附件列表 JSON 数组字符串 */
    private String attachments;
}
