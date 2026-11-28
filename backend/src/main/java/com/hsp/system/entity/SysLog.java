package com.hsp.system.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.hsp.common.CreateOnlyEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 操作日志表
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_log")
public class SysLog extends CreateOnlyEntity {

    private Long userId;
    private String username;
    private String realName;
    private String module;
    private String operation;
    private String method;
    private String params;
    /** SUCCESS / FAIL */
    private String result;
    private String errorMsg;
    private String ip;
    /** 耗时（毫秒） */
    private Integer costMs;
}
