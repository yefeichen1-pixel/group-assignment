package com.hsp.modules.message.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 留言主题 */
@Data
public class ThreadVO {

    private Long id;
    private String title;
    private String category;
    private String categoryName;
    private Long classId;
    private String className;
    private Long studentId;
    private String studentName;
    private Long parentId;
    private String parentName;
    private Long teacherId;
    private String teacherName;
    /** 发起人角色：PARENT / TEACHER */
    private String creatorRole;
    /** OPEN待回复/REPLIED已回复/CLOSED已关闭 */
    private String status;
    private Integer parentUnread;
    private Integer teacherUnread;
    /** 当前用户的未读条数 */
    private Integer unread;
    /** 当前用户的沟通对象ID / 姓名 */
    private Long counterpartId;
    private String counterpartName;
    private LocalDateTime lastReplyTime;
    private Long lastSenderId;
    private String lastSenderName;
    private Long replyCount;
    private LocalDateTime createdTime;
}
