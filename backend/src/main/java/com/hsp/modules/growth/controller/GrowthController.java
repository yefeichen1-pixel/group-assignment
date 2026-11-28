package com.hsp.modules.growth.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.modules.growth.dto.GrowthQuery;
import com.hsp.modules.growth.dto.GrowthRecordSaveRequest;
import com.hsp.modules.growth.dto.TermCommentSaveRequest;
import com.hsp.modules.growth.service.GrowthService;
import com.hsp.modules.growth.vo.GrowthOverviewVO;
import com.hsp.modules.growth.vo.GrowthRecordVO;
import com.hsp.modules.growth.vo.TermCommentVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 成长档案
 */
@Tag(name = "10-成长档案")
@RestController
@RequestMapping("/api/growth")
@RequiredArgsConstructor
public class GrowthController {

    private final GrowthService growthService;

    @Operation(summary = "成长档案维度字典")
    @GetMapping("/categories")
    public Result<List<Map<String, String>>> categories() {
        return Result.ok(growthService.categories());
    }

    @Operation(summary = "成长档案总览：各维度记录数、最近记录、学期评语")
    @GetMapping("/overview")
    public Result<GrowthOverviewVO> overview(@RequestParam(required = false) Long studentId) {
        return Result.ok(growthService.overview(studentId));
    }

    // ------------------------------ 成长记录 ------------------------------

    @Operation(summary = "成长记录（分页）")
    @GetMapping("/records")
    public Result<PageResult<GrowthRecordVO>> records(GrowthQuery query) {
        return Result.ok(growthService.pageRecords(query));
    }

    @Operation(summary = "成长记录详情")
    @GetMapping("/records/{id}")
    public Result<GrowthRecordVO> recordDetail(@PathVariable Long id) {
        return Result.ok(growthService.recordDetail(id));
    }

    @Operation(summary = "新增成长记录")
    @OpLog(module = "成长档案", value = "新增成长记录")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/records")
    public Result<Long> createRecord(@Valid @RequestBody GrowthRecordSaveRequest request) {
        return Result.ok(growthService.saveRecord(request));
    }

    @Operation(summary = "修改成长记录")
    @OpLog(module = "成长档案", value = "修改成长记录")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/records/{id}")
    public Result<Long> updateRecord(@PathVariable Long id, @Valid @RequestBody GrowthRecordSaveRequest request) {
        request.setId(id);
        return Result.ok(growthService.saveRecord(request));
    }

    @Operation(summary = "删除成长记录")
    @OpLog(module = "成长档案", value = "删除成长记录")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @DeleteMapping("/records/{id}")
    public Result<Void> deleteRecord(@PathVariable Long id) {
        growthService.deleteRecord(id);
        return Result.ok();
    }

    // ------------------------------ 学期评语 ------------------------------

    @Operation(summary = "学期评语（分页；学生/家长仅见已发布）")
    @GetMapping("/comments")
    public Result<PageResult<TermCommentVO>> comments(GrowthQuery query) {
        return Result.ok(growthService.pageComments(query));
    }

    @Operation(summary = "撰写 / 修改学期评语（班主任；publish=true 直接发布）")
    @OpLog(module = "成长档案", value = "撰写学期评语")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PostMapping("/comments")
    public Result<Long> saveComment(@Valid @RequestBody TermCommentSaveRequest request) {
        return Result.ok(growthService.saveComment(request));
    }

    @Operation(summary = "发布学期评语")
    @OpLog(module = "成长档案", value = "发布学期评语")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @PutMapping("/comments/{id}/publish")
    public Result<Void> publishComment(@PathVariable Long id) {
        growthService.publishComment(id);
        return Result.ok();
    }

    @Operation(summary = "删除学期评语")
    @OpLog(module = "成长档案", value = "删除学期评语")
    @RequireRole({Role.TEACHER, Role.ADMIN})
    @DeleteMapping("/comments/{id}")
    public Result<Void> deleteComment(@PathVariable Long id) {
        growthService.deleteComment(id);
        return Result.ok();
    }
}
