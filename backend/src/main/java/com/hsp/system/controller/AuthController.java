package com.hsp.system.controller;

import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.system.dto.LoginRequest;
import com.hsp.system.dto.PasswordRequest;
import com.hsp.system.dto.ProfileRequest;
import com.hsp.system.service.AuthService;
import com.hsp.system.vo.LoginVO;
import com.hsp.system.vo.UserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 认证与个人中心
 */
@Tag(name = "01-认证与个人中心")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "登录（返回 JWT token）")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequest request) {
        return Result.ok(authService.login(request));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        // JWT 为无状态令牌，退出登录由前端清除本地 token
        return Result.ok();
    }

    @Operation(summary = "当前登录用户信息")
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me());
    }

    @Operation(summary = "修改密码")
    @OpLog(module = "个人中心", value = "修改密码", saveParams = false)
    @PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody PasswordRequest request) {
        authService.changePassword(request);
        return Result.ok();
    }

    @Operation(summary = "修改个人资料")
    @OpLog(module = "个人中心", value = "修改个人资料")
    @PutMapping("/profile")
    public Result<Void> updateProfile(@RequestBody ProfileRequest request) {
        authService.updateProfile(request);
        return Result.ok();
    }
}
