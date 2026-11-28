package com.hsp.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置（springdoc / Swagger UI）
 * 访问地址：http://localhost:8080/swagger-ui.html
 */
@Configuration
public class OpenApiConfig {

    private static final String SECURITY_NAME = "Authorization";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("基于Web的高中家校协同智慧互通平台 API")
                        .description("学校、教师、学生、家长四方协同：通知发布、学业查看、作业推送、请假审批、成长档案、互动留言。"
                                + "登录成功后将返回的 token 填入右上角 Authorize（Bearer Token）即可调试需要登录的接口。")
                        .version("1.0.0"))
                .components(new Components().addSecuritySchemes(SECURITY_NAME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_NAME));
    }
}
