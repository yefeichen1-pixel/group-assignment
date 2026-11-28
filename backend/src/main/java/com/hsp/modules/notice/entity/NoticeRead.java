package com.hsp.modules.notice.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 通知阅读记录：谁在什么时间读了哪条通知
 */
@Data
@TableName("notice_read")
public class NoticeRead {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long noticeId;
    private Long userId;
    private LocalDateTime readTime;
}
