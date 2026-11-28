package com.hsp.security;

import com.hsp.common.BusinessException;
import com.hsp.common.annotation.RequireRole;
import com.hsp.common.enums.Role;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 登录拦截器：校验 JWT，构建当前用户上下文，并校验方法/类上的 {@link RequireRole} 角色限制。
 * 每次请求都会读取数据库中的用户状态，因此账号被停用、密码被重置后立即生效。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }
        String header = request.getHeader("Authorization");
        if (!StringUtils.hasText(header) || !header.startsWith("Bearer ")) {
            throw BusinessException.unauthorized("请先登录");
        }
        Claims claims = jwtUtil.parse(header.substring(7));
        Long userId = Long.valueOf(claims.getSubject());
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null || user.getStatus() == null || user.getStatus() != 1) {
            throw BusinessException.unauthorized("账号不存在或已被停用");
        }
        // 令牌版本与数据库不一致：说明签发之后修改过密码或重置过密码，旧令牌作废
        int currentVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        if (JwtUtil.versionOf(claims) != currentVersion) {
            throw BusinessException.unauthorized("登录状态已失效，请重新登录");
        }
        Role role = Role.of(user.getRole());
        Long classId = user.getClassId();
        Long studentId = null;
        if (role == Role.STUDENT) {
            studentId = user.getId();
        } else if (role == Role.PARENT) {
            studentId = user.getStudentId();
            if (studentId != null) {
                User child = userMapper.selectById(studentId);
                classId = child == null ? null : child.getClassId();
            }
        }
        UserContext.set(new LoginUser(user.getId(), user.getUsername(), user.getRealName(), role, classId, studentId));

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole != null && Arrays.stream(requireRole.value()).noneMatch(r -> r == role)) {
            throw BusinessException.forbidden("无权限执行该操作");
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
