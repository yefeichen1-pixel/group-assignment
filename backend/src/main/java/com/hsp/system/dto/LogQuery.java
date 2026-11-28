package com.hsp.system.dto;

import com.hsp.common.dto.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;

/** 操作日志查询条件 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LogQuery extends PageParam {

    /** 账号 / 姓名 */
    private String keyword;
    private String module;
    private LocalDate startDate;
    private LocalDate endDate;
}
