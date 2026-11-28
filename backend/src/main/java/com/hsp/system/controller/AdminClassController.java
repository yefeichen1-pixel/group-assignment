package com.hsp.system.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.system.dto.ClassQuery;
import com.hsp.system.dto.ClassSaveRequest;
import com.hsp.system.service.ClazzService;
import com.hsp.system.service.UserService;
import com.hsp.system.vo.ClazzVO;
import com.hsp.system.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 班级管理（学校管理员）
 */
@Tag(name = "11-班级管理")
@RestController
@RequestMapping("/api/admin/classes")
@RequiredArgsConstructor
@RequireRole(Role.ADMIN)
public class AdminClassController {

    private final ClazzService clazzService;
    private final UserService userService;

    @Operation(summary = "分页查询班级")
    @GetMapping
    public Result<PageResult<ClazzVO>> page(ClassQuery query) {
        return Result.ok(clazzService.page(query));
    }

    @Operation(summary = "新增班级")
    @OpLog(module = "班级管理", value = "新增班级")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ClassSaveRequest request) {
        return Result.ok(clazzService.save(request));
    }

    @Operation(summary = "修改班级")
    @OpLog(module = "班级管理", value = "修改班级")
    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody ClassSaveRequest request) {
        request.setId(id);
        return Result.ok(clazzService.save(request));
    }

    @Operation(summary = "删除班级")
    @OpLog(module = "班级管理", value = "删除班级")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        clazzService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "班级学生名单")
    @GetMapping("/{id}/students")
    public Result<List<UserVO>> students(@PathVariable Long id) {
        return Result.ok(userService.toVOs(userService.studentsOfClass(id)));
    }
}
