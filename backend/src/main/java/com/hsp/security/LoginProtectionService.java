package com.hsp.security;

import com.hsp.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录保护：同一账号在统计窗口内连续输错密码达到上限后，临时锁定一段时间，防止暴力破解。
 * 记录保存在内存中（单机部署适用），锁定到期或登录成功后自动清除。
 */
@Component
@RequiredArgsConstructor
public class LoginProtectionService {

    /** 单个账号的失败记录 */
    private static final class Attempt {
        int failures;
        long firstFailureAt;
        long lockedUntil;
    }

    private static final int MAX_CACHE_SIZE = 10_000;

    private final Map<String, Attempt> cache = new ConcurrentHashMap<>();
    private final AppProperties props;

    /** 该账号当前是否处于锁定状态 */
    public boolean isLocked(String username) {
        Attempt attempt = cache.get(key(username));
        return attempt != null && attempt.lockedUntil > System.currentTimeMillis();
    }

    /** 记录一次登录失败；达到上限时开始锁定 */
    public void recordFailure(String username) {
        long now = System.currentTimeMillis();
        cleanupIfTooLarge(now);
        cache.compute(key(username), (k, old) -> {
            Attempt attempt = old;
            if (attempt == null || now - attempt.firstFailureAt > windowMillis()) {
                attempt = new Attempt();
                attempt.firstFailureAt = now;
            }
            attempt.failures++;
            if (attempt.failures >= props.getLogin().getMaxFailures()) {
                attempt.lockedUntil = now + lockMillis();
            }
            return attempt;
        });
    }

    /** 登录成功或账号被管理员解锁后清除失败记录 */
    public void recordSuccess(String username) {
        cache.remove(key(username));
    }

    /** 剩余锁定秒数（用于提示） */
    public long remainingSeconds(String username) {
        Attempt attempt = cache.get(key(username));
        return attempt == null ? 0 : Math.max(0, (attempt.lockedUntil - System.currentTimeMillis()) / 1000);
    }

    private String key(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    private long windowMillis() {
        return props.getLogin().getWindowMinutes() * 60_000L;
    }

    private long lockMillis() {
        return props.getLogin().getLockMinutes() * 60_000L;
    }

    /** 防止长期运行后记录无限增长：超过阈值时清理已过期的记录 */
    private void cleanupIfTooLarge(long now) {
        if (cache.size() < MAX_CACHE_SIZE) {
            return;
        }
        cache.entrySet().removeIf(e -> e.getValue().lockedUntil < now && now - e.getValue().firstFailureAt > windowMillis());
    }
}
