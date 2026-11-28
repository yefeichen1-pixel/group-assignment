package com.hsp.system.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 班级分页查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ClassQuery extends PageParam {

    private String gradeName;
    private String keyword;
}
