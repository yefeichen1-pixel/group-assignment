package com.hsp.modules.message.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 留言查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ThreadQuery extends PageParam {

    /** OPEN待回复/REPLIED已回复/CLOSED已关闭 */
    private String status;
    private String category;
    /** 主题 / 关联学生姓名关键字 */
    private String keyword;
}
