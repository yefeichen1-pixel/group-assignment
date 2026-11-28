package com.hsp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hsp.common.PageResult;
import com.hsp.common.util.IpUtil;
import com.hsp.common.util.JsonUtil;
import com.hsp.system.dto.LogQuery;
import com.hsp.system.entity.SysLog;
import com.hsp.system.entity.User;
import com.hsp.system.mapper.SysLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 操作日志服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogService {

    private final SysLogMapper sysLogMapper;

    /**
     * 记录登录日志（登录接口不经过拦截器与切面，因此单独记录）。
     * 使用独立事务提交：登录失败时业务事务会回滚，但失败日志必须保留下来。
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordLogin(User user, String username, boolean success, String errorMsg) {
        try {
            SysLog sysLog = new SysLog();
            if (user != null) {
                sysLog.setUserId(user.getId());
                sysLog.setUsername(user.getUsername());
                sysLog.setRealName(user.getRealName());
            } else {
                sysLog.setParams(JsonUtil.toJson(Map.of("username", String.valueOf(username))));
            }
            sysLog.setModule("登录管理");
            sysLog.setOperation("用户登录");
            sysLog.setMethod("POST /api/auth/login");
            sysLog.setResult(success ? "SUCCESS" : "FAIL");
            sysLog.setErrorMsg(errorMsg);
            HttpServletRequest request = currentRequest();
            if (request != null) {
                sysLog.setIp(IpUtil.getIp(request));
            }
            sysLogMapper.insert(sysLog);
        } catch (Exception e) {
            log.warn("记录登录日志失败: {}", e.getMessage());
        }
    }

    public PageResult<SysLog> page(LogQuery query) {
        Page<SysLog> page = sysLogMapper.selectPage(query.mpPage(), Wrappers.<SysLog>lambdaQuery()
                .and(StringUtils.hasText(query.getKeyword()), w -> w
                        .like(SysLog::getUsername, query.getKeyword())
                        .or()
                        .like(SysLog::getRealName, query.getKeyword()))
                .eq(StringUtils.hasText(query.getModule()), SysLog::getModule, query.getModule())
                .ge(query.getStartDate() != null, SysLog::getCreatedTime,
                        query.getStartDate() == null ? null : query.getStartDate().atStartOfDay())
                .lt(query.getEndDate() != null, SysLog::getCreatedTime,
                        query.getEndDate() == null ? null : query.getEndDate().plusDays(1).atStartOfDay())
                .orderByDesc(SysLog::getId));
        return PageResult.of(page);
    }

    /** 按模块统计近 N 天的操作次数（用于首页图表） */
    public Map<String, Long> countByModule(int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        Map<String, Long> result = new LinkedHashMap<>();
        for (Map<String, Object> row : sysLogMapper.selectMaps(new QueryWrapper<SysLog>()
                .select("module AS module", "COUNT(*) AS cnt")
                .ge("created_time", since)
                .groupBy("module"))) {
            Object module = row.get("module");
            Object cnt = row.get("cnt");
            if (module != null && cnt != null) {
                result.put(String.valueOf(module), ((Number) cnt).longValue());
            }
        }
        return result;
    }

    public HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest();
        }
        return null;
    }
}
