package com.hsp.system.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.common.util.ExcelUtil;
import com.hsp.system.dto.UserQuery;
import com.hsp.system.dto.UserSaveRequest;
import com.hsp.system.service.AdminUserService;
import com.hsp.system.vo.UserVO;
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
 * 账号管理（学校管理员）
 */
@Tag(name = "10-账号管理")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
@RequireRole(Role.ADMIN)
public class AdminUserController {

    private final AdminUserService adminUserService;

    @Operation(summary = "分页查询账号")
    @GetMapping
    public Result<PageResult<UserVO>> page(UserQuery query) {
        return Result.ok(adminUserService.page(query));
    }

    @Operation(summary = "新增账号（默认密码见 application.yml，默认 123456）")
    @OpLog(module = "账号管理", value = "新增账号", saveParams = false)
    @PostMapping
    public Result<Long> create(@Valid @RequestBody UserSaveRequest request) {
        return Result.ok(adminUserService.save(request));
    }

    @Operation(summary = "修改账号")
    @OpLog(module = "账号管理", value = "修改账号")
    @PutMapping("/{id}")
    public Result<Long> update(@PathVariable Long id, @Valid @RequestBody UserSaveRequest request) {
        request.setId(id);
        return Result.ok(adminUserService.save(request));
    }

    @Operation(summary = "删除账号（已有业务数据的账号不可删除，只能停用）")
    @OpLog(module = "账号管理", value = "删除账号")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        adminUserService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "重置密码为默认密码")
    @OpLog(module = "账号管理", value = "重置密码")
    @PutMapping("/{id}/reset-password")
    public Result<Void> resetPassword(@PathVariable Long id) {
        adminUserService.resetPassword(id);
        return Result.ok();
    }

    @Operation(summary = "启用 / 停用账号")
    @OpLog(module = "账号管理", value = "启停账号")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        adminUserService.changeStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "下载学生导入模板")
    @GetMapping("/import-template")
    public void importTemplate(HttpServletResponse response) throws IOException {
        ExcelUtil.export(response, "学生导入模板", "学生名单", com.hsp.system.excel.StudentImportRow.class,
                adminUserService.importTemplate());
    }

    @Operation(summary = "批量导入学生到指定班级（自动创建家长账号）")
    @OpLog(module = "账号管理", value = "批量导入学生")
    @PostMapping("/import")
    public Result<Map<String, Object>> importStudents(@RequestParam Long classId,
                                                      @RequestParam("file") MultipartFile file) {
        return Result.ok(adminUserService.importStudents(classId, file));
    }

    @Operation(summary = "导出账号列表")
    @GetMapping("/export")
    public void export(HttpServletResponse response, @RequestParam(required = false) String role) throws IOException {
        List<com.hsp.system.excel.UserExportRow> rows = adminUserService.exportRows(role);
        ExcelUtil.export(response, "账号列表", "账号", com.hsp.system.excel.UserExportRow.class, rows);
    }
}
