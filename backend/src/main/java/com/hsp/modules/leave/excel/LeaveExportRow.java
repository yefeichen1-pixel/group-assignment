package com.hsp.modules.leave.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/** 请假记录导出行（时间统一格式化为字符串，避免 Excel 日期格式差异） */
@Data
public class LeaveExportRow {

    @ExcelProperty("请假单号")
    private String leaveNo;

    @ExcelProperty("学生")
    private String studentName;

    @ExcelProperty("班级")
    private String className;

    @ExcelProperty("申请人")
    private String applicantName;

    @ExcelProperty("类型")
    private String leaveType;

    @ExcelProperty("开始时间")
    private String startTime;

    @ExcelProperty("结束时间")
    private String endTime;

    @ExcelProperty("时长(小时)")
    private BigDecimal durationHours;

    @ExcelProperty("请假事由")
    private String reason;

    @ExcelProperty("状态")
    private String status;

    @ExcelProperty("提交时间")
    private String createdTime;
}
