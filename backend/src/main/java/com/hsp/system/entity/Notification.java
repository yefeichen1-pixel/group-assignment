package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.CreateOnlyEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 站内消息表（通知中心）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("notification")
public class Notification extends CreateOnlyEntity {

    /** 接收人用户ID */
    private Long userId;
    private String title;
    private String content;
    /** NOTICE/HOMEWORK/LEAVE/MESSAGE/SCORE/SYSTEM */
    private String notifType;
    /** 关联业务数据ID */
    private Long bizId;
    /** 前端跳转路由 */
    private String link;
    /** 1已读 0未读 */
    private Integer isRead;
    private java.time.LocalDateTime readTime;
}
