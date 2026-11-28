package com.hsp.modules.homework.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.homework.dto.HomeworkQuery;
import com.hsp.modules.homework.dto.HomeworkReviewRequest;
import com.hsp.modules.homework.dto.HomeworkSaveRequest;
import com.hsp.modules.homework.dto.HomeworkSubmitRequest;
import com.hsp.modules.homework.service.HomeworkService;
import com.hsp.modules.homework.vo.HomeworkVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 作业推送
 */
@Tag(name = "08-作业推送")
@RestController
@RequestMapping("/api/homework")
@RequiredArgsConstructor
public class HomeworkController {

    private final HomeworkService homeworkService;

    @Operation(summary = "作业列表（教师：自己发布的；学生/家长：本班作业及本人提交情况）")
    @GetMapping
    public Result<PageResult<HomeworkVO>> page(HomeworkQuery query) {
        return Result.ok(homeworkService.page(query));
    }

    @Operation(summary = "作业详情")
    @GetMapping("/{id}")
    public Result<HomeworkVO> detail(@PathVariable Long id) {
        return Result.ok(homeworkService.detail(id));
    }

    @Operation(summary = "布置作业（自动通知学生与家长）")
    @OpLog(module = "作业管理", value = "布置作业")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping
    public Result<Long> create(@Valid @RequestBody HomeworkSaveRequest request) {
        return Result.ok(homeworkService.save(request));
    }

    @Operation(summary = "修改作业")
    @OpLog(module = "作业管理", value = "修改作业")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody HomeworkSaveRequest request) {
        request.setId(id);
        return Result.ok(homeworkService.save(request));
    }

    @Operation(summary = "删除作业（有提交记录时不可删除）")
    @OpLog(module = "作业管理", value = "删除作业")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        homeworkService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "全班提交情况（教师/管理员）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/{id}/submissions")
    public Result<Map<String, Object>> submissions(@PathVariable Long id) {
        return Result.ok(homeworkService.submissions(id));
    }

    @Operation(summary = "批改作业（等级 + 评语）")
    @OpLog(module = "作业管理", value = "批改作业")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/submissions/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody HomeworkReviewRequest request) {
        homeworkService.review(id, request);
        return Result.ok();
    }

    @Operation(summary = "学生提交作业（截止后 72 小时内可补交，记为迟交）")
    @OpLog(module = "作业管理", value = "提交作业")
    @RequireRole(Role.STUDENT)
    @PostMapping("/{id}/submit")
    public Result<Void> submit(@PathVariable Long id, @Valid @RequestBody HomeworkSubmitRequest request) {
        homeworkService.submit(id, request);
        return Result.ok();
    }

    @Operation(summary = "家长督促：提醒孩子尽快完成作业")
    @OpLog(module = "作业管理", value = "督促作业")
    @RequireRole(Role.PARENT)
    @PostMapping("/{id}/urge")
    public Result<Void> urge(@PathVariable Long id) {
        homeworkService.urge(id);
        return Result.ok();
    }
}
