package com.hsp.config;

import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 前端页面路由转发：单 jar 部署时前端打包产物位于 classpath:/static，
 * 浏览器直接访问 /teacher/xxx 等前端路由时统一转发到 index.html，由 Vue Router 处理。
 * 开发模式下由 Vite 开发服务器负责，不会经过这里。
 */
@Controller
public class SpaController {

    private final boolean hasFrontend;

    public SpaController(ResourceLoader resourceLoader) {
        this.hasFrontend = resourceLoader.getResource("classpath:/static/index.html").exists();
    }

    @GetMapping("/")
    public String index() {
        return hasFrontend ? "forward:/index.html" : "redirect:/swagger-ui.html";
    }

    @GetMapping({"/login", "/profile/**", "/notifications/**", "/admin/**", "/teacher/**", "/parent/**", "/student/**"})
    public String forward() {
        return "forward:/index.html";
    }
}
