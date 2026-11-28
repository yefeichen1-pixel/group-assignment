package com.hsp.system.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/** 用户导出行 */
@Data
public class UserExportRow {

    @ExcelProperty("角色")
    private String role;

    @ExcelProperty("账号")
    private String username;

    @ExcelProperty("姓名")
    private String realName;

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("班级")
    private String className;

    @ExcelProperty("孩子姓名")
    private String childName;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("状态")
    private String status;
}
