package com.hsp.modules.leave.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.leave.dto.LeaveActionRequest;
import com.hsp.modules.leave.dto.LeaveApplyRequest;
import com.hsp.modules.leave.dto.LeaveQuery;
import com.hsp.modules.leave.service.LeaveService;
import com.hsp.modules.leave.vo.LeaveVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.Map;

/**
 * 请假审批
 */
@Tag(name = "09-请假审批")
@RestController
@RequestMapping("/api/leaves")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService leaveService;

    @Operation(summary = "请假记录（分页，按角色自动限定范围）")
    @GetMapping
    public Result<PageResult<LeaveVO>> page(LeaveQuery query) {
        return Result.ok(leaveService.page(query));
    }

    @Operation(summary = "请假统计（各状态数量、类型分布）")
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(leaveService.stats());
    }

    @Operation(summary = "导出请假记录 Excel（教师/管理员）")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @GetMapping("/export")
    public void export(LeaveQuery query, HttpServletResponse response) throws IOException {
        leaveService.export(query, response);
    }

    @Operation(summary = "请假详情（含审批流程记录）")
    @GetMapping("/{id}")
    public Result<LeaveVO> detail(@PathVariable Long id) {
        return Result.ok(leaveService.detail(id));
    }

    @Operation(summary = "提交请假申请（学生本人或家长）")
    @OpLog(module = "请假管理", value = "提交请假")
    @PostMapping
    public Result<LeaveVO> apply(@Valid @RequestBody LeaveApplyRequest request) {
        return Result.ok(leaveService.apply(request));
    }

    @Operation(summary = "撤回请假申请（申请人本人，审批完成前）")
    @OpLog(module = "请假管理", value = "撤回请假")
    @PutMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        leaveService.withdraw(id);
        return Result.ok();
    }

    @Operation(summary = "家长确认知晓")
    @OpLog(module = "请假管理", value = "家长确认请假")
    @RequireRole(Role.PARENT)
    @PostMapping("/{id}/ack")
    public Result<Void> ack(@PathVariable Long id) {
        leaveService.ack(id);
        return Result.ok();
    }

    @Operation(summary = "同意（班主任审批；超过阈值转学校审批）")
    @OpLog(module = "请假管理", value = "审批同意")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id, @Valid @RequestBody LeaveActionRequest request) {
        leaveService.approve(id, request);
        return Result.ok();
    }

    @Operation(summary = "驳回（必须填写审批意见）")
    @OpLog(module = "请假管理", value = "审批驳回")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @Valid @RequestBody LeaveActionRequest request) {
        leaveService.reject(id, request);
        return Result.ok();
    }
}
