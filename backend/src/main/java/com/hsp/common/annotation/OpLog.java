package com.hsp.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解：标注在 Controller 方法上，方法执行后自动写入 sys_log 表。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OpLog {

    /** 功能模块，如：通知管理 */
    String module();

    /** 操作描述，如：发布通知 */
    String value();

    /** 是否保存请求参数（涉及密码等敏感信息的接口设为 false） */
    boolean saveParams() default true;
}
