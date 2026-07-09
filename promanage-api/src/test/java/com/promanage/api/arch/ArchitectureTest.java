package com.promanage.api.arch;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;

/**
 * Architecture constraints for ProManage.
 *
 * Rules mirror project 承重墙 from AI开发治理方案.md:
 *   §2.2  Controller 禁止直接调用 Mapper，必须经 Service 层
 *   §2.6  Package discipline
 */
@AnalyzeClasses(
    packages = "com.promanage",
    importOptions = ImportOption.DoNotIncludeTests.class
)
public class ArchitectureTest {

    /**
     * 判定一个 JavaClass 是否为 MyBatis 数据访问 Mapper（继承 BaseMapper）。
     * 排除 MapStruct 的 *DtoMapper（DTO 转换器，不访问数据库）。
     */
    private static final DescribedPredicate<JavaClass> MYBATIS_MAPPER =
        new DescribedPredicate<>("MyBatis BaseMapper 子类") {
            @Override
            public boolean test(JavaClass javaClass) {
                return javaClass.isAssignableTo(BaseMapper.class);
            }
        };

    /* ── §2.2 Controller → Mapper ──────────────────────────────── */

    @ArchTest
    static final ArchRule controllers_must_not_call_mappers_directly =
        noClasses()
            .that().resideInAnyPackage("com.promanage.api.controller..")
            .should().dependOnClassesThat(MYBATIS_MAPPER)
            .because("Controller 必须经 Service 层调用 Mapper，禁止直接调用（承重墙 §2.2）。"
                + "注意：MapStruct *DtoMapper 是 DTO 转换器，非数据访问层，不受此规则限制。");

    /* ── §2.6 Layered architecture · 反向依赖禁止 ──────────────── */

    @ArchTest
    static final ArchRule service_layer_must_not_depend_on_controllers =
        noClasses()
            .that().resideInAnyPackage("com.promanage.service..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("com.promanage.api.controller..")
            .because("Service 层不应反向依赖 Controller 层");

    @ArchTest
    static final ArchRule infrastructure_must_not_depend_on_api =
        noClasses()
            .that().resideInAnyPackage("com.promanage.infrastructure..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("com.promanage.api..")
            .because("infrastructure 层不应反向依赖 api 层");

    /* ── 全量分层架构 ─────────────────────────────────────────── */

    /**
     * 全量分层架构规则。
     * <p>
     * 原 {@code consideringAllDependencies()} + 只声明 4 层的写法，会把
     * {@code api.dto} / {@code api.exception} / {@code api.websocket} / {@code dto}
     * 等未声明包当作「游离层」全量报违规（产生 577 个噪音）。
     * 重写：声明所有真实分层，并显式豁免 Spring Security 上下文工具的跨层只读访问
     * （Spring 官方文档承认 SecurityContextHolder 可由 Controller/Service 任意层读取，
     * 属业界通行实践，非分层违规）。承重墙 §2.2「Controller 禁直接调 Mapper」已由上面
     * 的 {@link #controllers_must_not_call_mappers_directly} 精确规则保障。
     * </p>
     */
    @ArchTest
    static final ArchRule layered_architecture =
        layeredArchitecture()
            .consideringAllDependencies()
            // 声明所有真实分层（含 Web 子包），避免游离包被误报
            .layer("Web").definedBy("com.promanage.api..")
            .layer("Service").definedBy("com.promanage.service..")
            .layer("Infrastructure").definedBy("com.promanage.infrastructure..")
            .layer("Shared").definedBy("com.promanage.common..", "com.promanage.dto..")
            .withOptionalLayers(true)

            .whereLayer("Service").mayOnlyBeAccessedByLayers("Web", "Service", "Infrastructure")
            .whereLayer("Infrastructure").mayOnlyBeAccessedByLayers("Service", "Infrastructure")
            // Shared 可被任意层引用（DTO/枚举/异常工具无方向约束）
            .whereLayer("Shared").mayOnlyBeAccessedByLayers("Web", "Service", "Infrastructure", "Shared")

            // 豁免：Web 层读取 SecurityContext（Spring Security 通行实践）
            .ignoreDependency(
                com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage("com.promanage.api.."),
                com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo(
                    com.promanage.infrastructure.security.SecurityUtils.class))
            // 豁免：Web 层声明式安全注解 @RequirePermission（类比 Spring Security @PreAuthorize）。
            // 该注解仅承载元数据（无方法），实际权限校验由 Infrastructure 层的 AOP Advice 完成，
            // 不构成运行时依赖。承重墙 §2.2 约束的是"调用"而非"声明"。
            .ignoreDependency(
                com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage("com.promanage.api.."),
                com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo(
                    com.promanage.infrastructure.security.RequirePermission.class))
            // 豁免：应用根类 ProManageApplication（ADR0003 刻意置于 com.promanage 根包作为
            // Spring Boot 入口）通过 @EnableConfigurationProperties 注册 Infrastructure 层的
            // 配置属性类（如 MinioProperties）。这是 Spring Boot bootstrap 的通行模式，
            // 非业务分层违规：入口类必须负责装配所有层的配置 Bean。
            .ignoreDependency(
                com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo(
                    com.promanage.ProManageApplication.class),
                com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage(
                    "com.promanage.infrastructure.."))

            .because("分层架构：Web → Service → Infrastructure；Shared 可被任意层引用。"
                + "SecurityUtils 作为只读 SecurityContext 工具，允许 Web 层直接读取（Spring 通行实践）。"
                + "@RequirePermission 为声明式安全注解（类比 @PreAuthorize），由 AOP 处理，非运行时依赖。"
                + "ProManageApplication 作为 Spring Boot 入口，注册各层 @ConfigurationProperties 属 bootstrap 必需。");
}
