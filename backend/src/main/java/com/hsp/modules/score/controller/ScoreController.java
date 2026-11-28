package com.hsp.modules.score.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.dto.PageParam;
import com.hsp.common.enums.Role;
import com.hsp.modules.score.dto.ScoreBatchRequest;
import com.hsp.modules.score.service.ScoreService;
import com.hsp.modules.score.vo.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 学业成绩：录入 / 导入导出 / 查询 / 分析
 */
@Tag(name = "07-学业成绩")
@RestController
@RequestMapping("/api/scores")
@RequiredArgsConstructor
public class ScoreController {

    private final ScoreService scoreService;

    // ------------------------- 成绩录入（教师 / 管理员） -------------------------

    @Operation(summary = "成绩录入页数据：班级学生 + 已录成绩")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/entry")
    public Result<List<ScoreEntryItemVO>> entry(@RequestParam Long examId,
                                                @RequestParam Long classId,
                                                @RequestParam Long subjectId) {
        return Result.ok(scoreService.entry(examId, classId, subjectId));
    }

    @Operation(summary = "批量保存成绩")
    @OpLog(module = "成绩管理", value = "录入成绩")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/batch")
    public Result<Integer> saveBatch(@Valid @RequestBody ScoreBatchRequest request) {
        return Result.ok(scoreService.saveBatch(request));
    }

    @Operation(summary = "下载成绩录入模板（已预填学生名单）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/import-template")
    public void importTemplate(@RequestParam Long examId, @RequestParam Long classId, @RequestParam Long subjectId,
                               HttpServletResponse response) throws IOException {
        scoreService.importTemplate(examId, classId, subjectId, response);
    }

    @Operation(summary = "Excel 导入成绩（列：学号、姓名、成绩、备注）")
    @OpLog(module = "成绩管理", value = "导入成绩")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/import")
    public Result<Map<String, Object>> importScores(@RequestParam Long examId,
                                                    @RequestParam Long classId,
                                                    @RequestParam Long subjectId,
                                                    @RequestParam("file") MultipartFile file) {
        return Result.ok(scoreService.importScores(examId, classId, subjectId, file));
    }

    @Operation(summary = "导出班级全科成绩 Excel")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/export")
    public void export(@RequestParam Long examId, @RequestParam Long classId,
                       HttpServletResponse response) throws IOException {
        scoreService.exportClass(examId, classId, response);
    }

    @Operation(summary = "班级成绩表（分页，可按姓名/学号搜索）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/list")
    public Result<PageResult<ClassScoreRowVO>> classScores(@RequestParam Long examId,
                                                           @RequestParam Long classId,
                                                           @RequestParam(required = false) String keyword,
                                                           PageParam page) {
        return Result.ok(scoreService.classScores(examId, classId, keyword, page));
    }

    // ------------------------- 统计分析（教师 / 管理员） -------------------------

    @Operation(summary = "班级成绩分析报告")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/analysis")
    public Result<ClassAnalysisVO> analysis(@RequestParam Long examId, @RequestParam Long classId) {
        return Result.ok(scoreService.classAnalysis(examId, classId));
    }

    @Operation(summary = "年级各班平均分对比")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/class-compare")
    public Result<List<ClassAvgVO>> classCompare(@RequestParam Long examId) {
        return Result.ok(scoreService.classCompare(examId));
    }

    // ------------------------- 成绩查看（学生 / 家长，教师可查任课班级学生） -------------------------

    @Operation(summary = "历次考试成绩")
    @GetMapping("/my-exams")
    public Result<List<MyExamVO>> myExams() {
        return Result.ok(scoreService.myExams());
    }

    @Operation(summary = "某次考试的完整成绩（含单科排名、班级/年级平均分）")
    @GetMapping("/my")
    public Result<MyExamVO> my(@RequestParam Long examId,
                               @RequestParam(required = false) Long studentId) {
        return Result.ok(scoreService.myExam(examId, studentId));
    }

    @Operation(summary = "成绩趋势（可按单科）")
    @GetMapping("/trend")
    public Result<List<TrendItemVO>> trend(@RequestParam(required = false) Long studentId,
                                           @RequestParam(required = false) Long subjectId) {
        return Result.ok(scoreService.trend(studentId, subjectId));
    }

    @Operation(summary = "学情报告（自动生成分析结论与建议）")
    @GetMapping("/report")
    public Result<ScoreReportVO> report(@RequestParam Long examId,
                                        @RequestParam(required = false) Long studentId) {
        return Result.ok(scoreService.report(examId, studentId));
    }
}
