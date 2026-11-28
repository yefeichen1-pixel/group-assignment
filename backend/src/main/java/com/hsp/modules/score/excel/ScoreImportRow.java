package com.hsp.modules.score.excel;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;

/** 成绩导入模板行 */
@Data
public class ScoreImportRow {

    @ExcelProperty("学号")
    private String studentNo;

    @ExcelProperty("姓名")
    private String realName;

    @ExcelProperty("成绩")
    private BigDecimal score;

    @ExcelProperty("备注")
    private String remark;
}
