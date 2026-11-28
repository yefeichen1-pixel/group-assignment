package com.hsp.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 安全响应头过滤器：
 * - X-Content-Type-Options: nosniff，禁止浏览器猜测 MIME 类型（防止把上传内容当成脚本执行）；
 * - X-Frame-Options: DENY，防止页面被嵌入 iframe（防点击劫持）；
 * - 接口响应不缓存；
 * - 用户上传的非图片/音视频文件增加 Content-Security-Policy: sandbox，即使内容含脚本也无法执行。
 */
@Component
@Order(0)
public class SecurityHeaderFilter extends OncePerRequestFilter {

    /** 可安全内联预览的类型；其余上传文件一律放入沙箱 */
    private static final Set<String> INLINE_SAFE_EXT = Set.of(
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "mp3", "wav", "m4a", "mp4");

    private static final Pattern EXT = Pattern.compile("^.+\\.([A-Za-z0-9]{1,5})$");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        String path = request.getRequestURI();
        if (path.startsWith(request.getContextPath() + "/api/")) {
            response.setHeader("Cache-Control", "no-store");
        } else if (path.startsWith(request.getContextPath() + "/upload/")) {
            String ext = extensionOf(path);
            if (!INLINE_SAFE_EXT.contains(ext)) {
                response.setHeader("Content-Security-Policy", "sandbox");
                response.setHeader("Cache-Control", "private, max-age=3600");
            }
        }
        chain.doFilter(request, response);
    }

    private String extensionOf(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        java.util.regex.Matcher m = EXT.matcher(name);
        return m.find() ? m.group(1).toLowerCase(java.util.Locale.ROOT) : "";
    }
}
