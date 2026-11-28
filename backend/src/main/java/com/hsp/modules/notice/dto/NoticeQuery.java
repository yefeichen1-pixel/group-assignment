package com.hsp.modules.notice.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 通知查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NoticeQuery extends PageParam {

    /** 标题关键字 */
    private String keyword;
    /** SCHOOL/GRADE/CLASS/ACTIVITY/URGENT */
    private String noticeType;
    /** DRAFT/PUBLISHED/WITHDRAWN（仅“我发布的”列表有效） */
    private String status;
}
