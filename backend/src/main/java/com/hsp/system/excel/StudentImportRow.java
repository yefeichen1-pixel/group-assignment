package com.hsp.system.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 学生导入模板行 */
@Data
public class StudentImportRow {

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("姓名")
    private String realName;

    @ExcelProperty("性别")
    private String gender;

    @ExcelProperty("手机号")
    private String phone;
}
