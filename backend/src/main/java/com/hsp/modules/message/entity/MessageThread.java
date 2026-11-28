package com.hsp.modules.message.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 互动留言主题（家长 ↔ 教师，按主题留存沟通记录）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("message_thread")
public class MessageThread extends BaseEntity {

    private String title;
    /** CONSULT学业咨询/SUGGEST建议意见/HELP求助/THANKS感谢/OTHER其他 */
    private String category;
    private Long classId;
    /** 关联学生 */
    private Long studentId;
    private Long parentId;
    private Long teacherId;
    /** 发起人角色：PARENT / TEACHER */
    private String creatorRole;
    /** OPEN待回复/REPLIED已回复/CLOSED已关闭 */
    private String status;
    private Integer parentUnread;
    private Integer teacherUnread;
    private LocalDateTime lastReplyTime;
    private Long lastSenderId;
}
