package com.promanage.common.audit;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 审计日志注解
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Auditable {

    /**
     * 审计动作，如 CREATE/UPDATE/DELETE/READ_SENSITIVE
     */
    String action() default "";

    /**
     * 资源类型，如 Document/Task/User
     */
    String resourceType() default "";
}
