package com.hsp.modules.notice.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 通知公告
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("notice")
public class Notice extends BaseEntity {

    private String title;
    private String content;
    /** SCHOOL学校公告/GRADE年级通知/CLASS班级通知/ACTIVITY活动通知/URGENT紧急通知 */
    private String noticeType;
    /** ALL全校/GRADE年级/CLASS班级 */
    private String scopeType;
    private String targetGrade;
    private Long targetClassId;
    private Long publisherId;
    private LocalDateTime publishTime;
    /** 1置顶 0否 */
    private Integer isTop;
    /** DRAFT草稿/PUBLISHED已发布/WITHDRAWN已撤回 */
    private String status;
    /** 附件列表 JSON 数组字符串 */
    private String attachments;
}
