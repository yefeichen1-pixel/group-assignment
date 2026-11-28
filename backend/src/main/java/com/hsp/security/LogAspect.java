package com.hsp.security;

import com.hsp.common.Result;
import com.hsp.common.annotation.OpLog;
import com.hsp.common.util.IpUtil;
import com.hsp.common.util.JsonUtil;
import com.hsp.system.entity.SysLog;
import com.hsp.system.mapper.SysLogMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.util.Arrays;

/**
 * 操作日志切面：拦截标注了 {@link OpLog} 的接口方法，记录操作人、模块、参数、结果、耗时、IP。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class LogAspect {

    private final SysLogMapper sysLogMapper;

    @Around("@annotation(opLog)")
    public Object around(ProceedingJoinPoint pjp, OpLog opLog) throws Throwable {
        long start = System.currentTimeMillis();
        try {
            Object result = pjp.proceed();
            save(pjp, opLog, result, null, System.currentTimeMillis() - start);
            return result;
        } catch (Throwable ex) {
            save(pjp, opLog, null, ex, System.currentTimeMillis() - start);
            throw ex;
        }
    }

    private void save(ProceedingJoinPoint pjp, OpLog opLog, Object result, Throwable ex, long cost) {
        try {
            SysLog sysLog = new SysLog();
            LoginUser user = UserContext.getOrNull();
            if (user != null) {
                sysLog.setUserId(user.userId());
                sysLog.setUsername(user.username());
                sysLog.setRealName(user.realName());
            }
            sysLog.setModule(opLog.module());
            sysLog.setOperation(opLog.value());
            MethodSignature signature = (MethodSignature) pjp.getSignature();
            sysLog.setMethod(signature.getDeclaringTypeName() + "#" + signature.getName());

            if (opLog.saveParams()) {
                try {
                    Object[] args = Arrays.stream(pjp.getArgs())
                            .filter(arg -> !(arg instanceof HttpServletRequest || arg instanceof HttpServletResponse
                                    || arg instanceof MultipartFile || arg instanceof BindingResult))
                            .toArray();
                    String params = JsonUtil.toJson(args);
                    sysLog.setParams(params.length() > 4000 ? params.substring(0, 4000) : params);
                } catch (Exception e) {
                    sysLog.setParams("参数序列化失败");
                }
            }

            if (ex == null) {
                boolean success = !(result instanceof Result<?> r) || r.getCode() == Result.SUCCESS;
                sysLog.setResult(success ? "SUCCESS" : "FAIL");
                if (!success) {
                    sysLog.setErrorMsg(truncate(((Result<?>) result).getMessage(), 500));
                }
            } else {
                sysLog.setResult("FAIL");
                sysLog.setErrorMsg(truncate(ex.getMessage(), 500));
            }

            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                sysLog.setIp(IpUtil.getIp(attrs.getRequest()));
                String method = attrs.getRequest().getMethod();
                sysLog.setMethod(method + " " + attrs.getRequest().getRequestURI() + " -> " + sysLog.getMethod());
            }
            sysLog.setCostMs((int) Math.min(cost, Integer.MAX_VALUE));
            sysLogMapper.insert(sysLog);
        } catch (Exception e) {
            log.warn("保存操作日志失败: {}", e.getMessage());
        }
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() > max ? text.substring(0, max) : text;
    }
}
