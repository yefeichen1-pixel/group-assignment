package com.hsp.system.controller;

import com.hsp.common.PageResult;
import com.hsp.common.Result;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.system.dto.LogQuery;
import com.hsp.system.entity.SysLog;
import com.hsp.system.service.LogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 操作日志（学校管理员）
 */
@Tag(name = "13-操作日志")
@RestController
@RequestMapping("/api/admin/logs")
@RequiredArgsConstructor
@RequireRole(Role.ADMIN)
public class AdminLogController {

    private final LogService logService;

    @Operation(summary = "分页查询操作日志")
    @GetMapping
    public Result<PageResult<SysLog>> page(LogQuery query) {
        return Result.ok(logService.page(query));
    }
}
