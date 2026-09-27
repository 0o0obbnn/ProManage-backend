package com.promanage.api.security;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;

@AnalyzeClasses(packages = "com.promanage.api.controller")
public class SecurityScanTest {

    @ArchTest
    public static final ArchRule controllersShouldBeSecured = methods()
            .that().arePublic()
            .and().areDeclaredInClassesThat().haveSimpleNameNotEndingWith("AuthController")
            .and().areDeclaredInClassesThat().haveSimpleNameNotEndingWith("TestController")
            .and(new DescribedPredicate<JavaMethod>("be an HTTP endpoint") {
                @Override
                public boolean test(JavaMethod method) {
                    return method.isAnnotatedWith(RequestMapping.class)
                            || method.isAnnotatedWith(GetMapping.class)
                            || method.isAnnotatedWith(PostMapping.class)
                            || method.isAnnotatedWith(PutMapping.class)
                            || method.isAnnotatedWith(DeleteMapping.class)
                            || method.isAnnotatedWith(PatchMapping.class);
                }
            })
            .should(new ArchCondition<JavaMethod>("be annotated with @PreAuthorize") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    boolean hasPreAuthorize = method.isAnnotatedWith(PreAuthorize.class)
                            || method.getOwner().isAnnotatedWith(PreAuthorize.class);
                    if (!hasPreAuthorize) {
                        events.add(SimpleConditionEvent.violated(method, 
                            String.format("Method %s.%s is an HTTP endpoint but is not annotated with @PreAuthorize", 
                                method.getOwner().getName(), method.getName())));
                    } else {
                        // SP-6 B-P0-14: 强制校验 permitAll() 滥用(方法级 + 类级),公开端点白名单过滤
                        PreAuthorize methodAnnotation = method.reflect().getAnnotation(PreAuthorize.class);
                        PreAuthorize classAnnotation = method.getOwner().reflect().getAnnotation(PreAuthorize.class);
                        boolean methodPermitAll = methodAnnotation != null && "permitAll()".equals(methodAnnotation.value());
                        boolean classPermitAll = classAnnotation != null && "permitAll()".equals(classAnnotation.value());
                        if (methodPermitAll || classPermitAll) {
                            boolean isAllowed = method.getOwner().getSimpleName().equals("FolderShareController")
                                    && method.getName().equals("accessByToken");
                            if (!isAllowed) {
                                events.add(SimpleConditionEvent.violated(method,
                                    String.format("Method %s.%s uses permitAll() but is not in the public endpoint whitelist",
                                        method.getOwner().getName(), method.getName())));
                            }
                        }
                    }
                }
            });
}
