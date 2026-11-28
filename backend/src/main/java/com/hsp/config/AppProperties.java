package com.hsp.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 平台自定义配置（application.yml 中 hsp 节点）
 */
@Data
@Component
@ConfigurationProperties(prefix = "hsp")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Login login = new Login();
    private Cors cors = new Cors();
    /** 附件保存目录 */
    private String uploadDir = "./upload";
    /** 新建账号 / 重置密码的默认密码 */
    private String defaultPassword = "123456";
    /** 请假时长超过该小时数时，班主任审批后还需学校审批 */
    private long leaveSchoolThresholdHours = 72;

    /** 上传目录的绝对路径 */
    public Path uploadPath() {
        return Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Data
    public static class Jwt {
        /** 签名密钥（不少于 32 个字符） */
        private String secret;
        /** 登录有效期（小时） */
        private int expireHours = 24;
    }

    /** 登录保护：连续失败锁定 */
    @Data
    public static class Login {
        /** 统计窗口内允许的最大连续失败次数 */
        private int maxFailures = 5;
        /** 达到上限后的锁定时长（分钟） */
        private int lockMinutes = 10;
        /** 失败次数的统计窗口（分钟） */
        private int windowMinutes = 15;
    }

    /** 跨域：允许的前端来源（Ant 风格通配），生产环境建议配置为学校域名 */
    @Data
    public static class Cors {
        private List<String> allowedOriginPatterns = new ArrayList<>(List.of("*"));
    }
}
