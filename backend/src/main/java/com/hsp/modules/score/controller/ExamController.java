package com.hsp.modules.score.controller;

import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.score.dto.ExamSaveRequest;
import com.hsp.modules.score.service.ExamService;
import com.hsp.modules.score.vo.ExamVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 考试管理
 */
@Tag(name = "06-考试管理")
@RestController
@RequestMapping("/api/exams")
@RequiredArgsConstructor
public class ExamController {

    private final ExamService examService;

    @Operation(summary = "考试列表（学生/家长仅可见本年级已发布的考试）")
    @GetMapping
    public Result<List<ExamVO>> list(@RequestParam(required = false) Long termId,
                                     @RequestParam(required = false) String gradeName,
                                     @RequestParam(required = false) String status) {
        return Result.ok(examService.list(termId, gradeName, status));
    }

    @Operation(summary = "考试详情")
    @GetMapping("/{id}")
    public Result<ExamVO> detail(@PathVariable Long id) {
        return Result.ok(examService.detail(id));
    }

    @Operation(summary = "新增考试（管理员）")
    @OpLog(module = "考试管理", value = "新增考试")
    @RequireRole(Role.ADMIN)
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ExamSaveRequest request) {
        return Result.ok(examService.save(request));
    }

    @Operation(summary = "修改考试（管理员）")
    @OpLog(module = "考试管理", value = "修改考试")
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody ExamSaveRequest request) {
        request.setId(id);
        return Result.ok(examService.save(request));
    }

    @Operation(summary = "发布考试：计算排名，家长学生可见，并发送通知（管理员）")
    @OpLog(module = "考试管理", value = "发布考试")
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}/publish")
    public Result<Void> publish(@PathVariable Long id) {
        examService.publish(id);
        return Result.ok();
    }

    @Operation(summary = "撤销发布，回到录入中（管理员）")
    @OpLog(module = "考试管理", value = "撤销发布")
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}/unpublish")
    public Result<Void> unpublish(@PathVariable Long id) {
        examService.unpublish(id);
        return Result.ok();
    }

    @Operation(summary = "删除考试（连同成绩）")
    @OpLog(module = "考试管理", value = "删除考试")
    @RequireRole(Role.ADMIN)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        examService.delete(id);
        return Result.ok();
    }
}
