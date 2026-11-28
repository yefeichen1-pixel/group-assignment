package com.hsp.modules.homework.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 作业查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class HomeworkQuery extends PageParam {

    private Long classId;
    private Long subjectId;
    /** PUBLISHED/CLOSED/FINISHED */
    private String status;
    private String keyword;
}
