package com.hsp.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hsp.common.BusinessException;
import com.hsp.common.enums.Role;
import com.hsp.config.AppProperties;
import com.hsp.security.JwtUtil;
import com.hsp.security.LoginProtectionService;
import com.hsp.security.UserContext;
import com.hsp.system.dto.LoginRequest;
import com.hsp.system.dto.PasswordRequest;
import com.hsp.system.dto.ProfileRequest;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.UserMapper;
import com.hsp.system.vo.LoginVO;
import com.hsp.system.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

/**
 * 认证与个人中心服务
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    /** 账号不存在时用于占位比较的 BCrypt 哈希，避免通过响应时间判断账号是否存在 */
    private static final String DUMMY_HASH =
            "$2a$10$N.zmdr9k7uOCQb376NoUnuTJ8iAt6Z5EHsM8lE9lBOsl7iKTVKIUi";

    private final UserMapper userMapper;
    private final UserService userService;
    private final LogService logService;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AppProperties props;
    private final LoginProtectionService loginProtection;

    @Transactional(rollbackFor = Exception.class)
    public LoginVO login(LoginRequest request) {
        String username = request.getUsername().trim();
        // 连续失败达到上限：临时锁定，无论密码是否正确都拒绝登录
        if (loginProtection.isLocked(username)) {
            logService.recordLogin(null, username, false, "账号因连续登录失败被临时锁定");
            throw new BusinessException("登录失败次数过多，账号已临时锁定，请 "
                    + (loginProtection.remainingSeconds(username) + 59) / 60 + " 分钟后再试");
        }
        User user = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, username).last("LIMIT 1"));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            if (user == null) {
                passwordEncoder.matches(request.getPassword(), DUMMY_HASH);
            }
            loginProtection.recordFailure(username);
            logService.recordLogin(null, username, false, "账号或密码错误");
            throw new BusinessException("账号或密码错误");
        }
        if (user.getStatus() == null || user.getStatus() != 1) {
            logService.recordLogin(user, username, false, "账号已停用");
            throw new BusinessException("账号已被停用，请联系管理员");
        }
        loginProtection.recordSuccess(username);
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, user.getId())
                .set(User::getLastLoginTime, LocalDateTime.now()));
        String token = jwtUtil.generate(user.getId(), Role.of(user.getRole()), user.getTokenVersion());
        logService.recordLogin(user, username, true, null);
        return new LoginVO(token, userService.toVO(user));
    }

    /** 当前登录用户信息 */
    public UserVO me() {
        return userService.toVO(userService.get(UserContext.getUserId()));
    }

    /**
     * 修改密码：成功后令牌版本加 1，当前登录状态立即失效，需使用新密码重新登录。
     */
    public void changePassword(PasswordRequest request) {
        User user = userService.get(UserContext.getUserId());
        if (!passwordEncoder.matches(request.getOldPassword(), user.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (request.getNewPassword().equals(request.getOldPassword())) {
            throw BusinessException.param("新密码不能与原密码相同");
        }
        bumpTokenVersion(user.getId(), passwordEncoder.encode(request.getNewPassword()));
    }

    public void updateProfile(ProfileRequest request) {
        User user = userService.get(UserContext.getUserId());
        String phone = StringUtils.hasText(request.getPhone()) ? request.getPhone().trim() : null;
        String email = StringUtils.hasText(request.getEmail()) ? request.getEmail().trim() : null;
        if (phone != null && !PHONE.matcher(phone).matches()) {
            throw BusinessException.param("手机号格式不正确");
        }
        if (email != null && !EMAIL.matcher(email).matches()) {
            throw BusinessException.param("邮箱格式不正确");
        }
        if (StringUtils.hasText(request.getAvatar()) && !request.getAvatar().startsWith("/upload/")) {
            throw BusinessException.param("头像地址不合法");
        }
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, user.getId())
                .set(User::getPhone, phone)
                .set(User::getEmail, email)
                .set(User::getAvatar, StringUtils.hasText(request.getAvatar()) ? request.getAvatar() : null));
    }

    /**
     * 更新密码并使旧令牌失效。用户自行修改密码与管理员重置密码都走这里。
     *
     * @param encodedPassword 已加密的新密码
     */
    public void bumpTokenVersion(Long userId, String encodedPassword) {
        userMapper.update(null, Wrappers.<User>lambdaUpdate()
                .eq(User::getId, userId)
                .set(User::getPassword, encodedPassword)
                .setSql("token_version = token_version + 1"));
    }
}
