package com.promanage;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * ProManage 项目管理系统主应用类（应用根包 {@code com.promanage}）。
 * <p>
 * 主类置于根包，使 Spring Modulith（ADR0003）以 {@code com.promanage} 为模块命名空间根，
 * 其直接子包（api / service / common / infrastructure / dto）被识别为应用模块。
 * 技术分层现状下的跨层依赖通过各模块 package-info 的 {@code allowedDependencies} 显式声明，
 * 严格 verify 的完整启用绑定业务包重组（ADR0003 step2，M1+）。
 * </p>
 */
@SpringBootApplication(
        scanBasePackages = {
                "com.promanage.api",
                "com.promanage.service",
                "com.promanage.infrastructure",
                "com.promanage.common",
                "com.promanage.dto"
        },
        exclude = {
                org.springframework.boot.autoconfigure.elasticsearch.ElasticsearchRestClientAutoConfiguration.class,
                org.springframework.boot.autoconfigure.data.elasticsearch.ElasticsearchDataAutoConfiguration.class,
                org.springframework.boot.autoconfigure.data.elasticsearch.ElasticsearchRepositoriesAutoConfiguration.class
        }
)
@MapperScan(value = "com.promanage.service.mapper", annotationClass = org.apache.ibatis.annotations.Mapper.class)
// PMD.UseUtilityClass 抑制：Spring Boot 入口类由框架实例化（@Configuration CGLIB 增强），不能收窄/加 final 构造器
@EnableCaching
@EnableAsync
@EnableScheduling
@EnableTransactionManagement
@EnableConfigurationProperties(com.promanage.infrastructure.minio.MinioProperties.class)
public class ProManageApplication {

    public static void main(final String[] args) {
        printStartupBanner();
        SpringApplication.run(ProManageApplication.class, args);
        printStartupSuccess();
    }

    @SuppressWarnings("PMD.SystemPrintln") // 启动横幅需在日志系统初始化前直接输出到控制台
    private static void printStartupBanner() {
        System.out.println("\n" +
                "================================================\n" +
                "   _____           __  __                            \n" +
                "  |  __ \\         |  \\/  |                           \n" +
                "  | |__) | __ ___ | \\  / | __ _ _ __   __ _  __ _  ___ \n" +
                "  |  ___/ '__/ _ \\| |\\/| |/ _` | '_ \\ / _` |/ _` |/ _ \\\n" +
                "  | |   | | | (_) | |  | | (_| | | | | (_| | (_| |  __/\n" +
                "  |_|   |_|  \\___/|_|  |_|\\__,_|_| |_|\\__,_|\\__, |\\___|\n" +
                "                                             __/ |     \n" +
                "                                            |___|      \n" +
                "   Project & Document Management System\n" +
                "   Version: 1.0.0-SNAPSHOT\n" +
                "   Spring Boot: 3.5.6\n" +
                "================================================\n");
    }

    @SuppressWarnings("PMD.SystemPrintln") // 同上：启动成功横幅先于日志系统
    private static void printStartupSuccess() {
        System.out.println("\n" +
                "================================================\n" +
                "  ProManage Application Started Successfully!\n" +
                "  \n" +
                "  Application URL: http://localhost:8080\n" +
                "  Swagger UI: http://localhost:8080/swagger-ui.html\n" +
                "  API Docs: http://localhost:8080/v3/api-docs\n" +
                "  Actuator Health: http://localhost:8080/actuator/health\n" +
                "  \n" +
                "  Ready to accept requests...\n" +
                "================================================\n");
    }
}
