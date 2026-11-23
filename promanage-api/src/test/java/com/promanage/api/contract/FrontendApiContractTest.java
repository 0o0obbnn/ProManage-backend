package com.promanage.api.contract;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertTrue;

class FrontendApiContractTest {

    private static final Pattern API_CALL_PATTERN = Pattern.compile(
            "\\b(get|post|put|del)\\s*(?:<[^>]*>)?\\(\\s*([`'])((?:\\\\.|(?!\\2).)*)\\2",
            Pattern.DOTALL
    );

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldMatchFrontendApiContract() throws Exception {
        List<ApiEndpoint> frontendEndpoints = loadFrontendEndpoints();
        Set<String> backendRouteSet = loadBackendRouteSet();

        List<EndpointMismatch> mismatches = frontendEndpoints.stream()
                .filter(endpoint -> !backendRouteSet.contains(routeKey(endpoint.method(), endpoint.pathTemplate())))
                .map(endpoint -> new EndpointMismatch(endpoint.method(), endpoint.pathTemplate(), endpoint.source()))
                .collect(Collectors.toList());

        writeDiffReport(frontendEndpoints, backendRouteSet, mismatches);

        assertTrue(
                mismatches.isEmpty(),
                () -> "Frontend-backend contract mismatch found: " + mismatches.size()
                        + ". See target/frontend-backend-diff.md"
        );
    }

    private List<ApiEndpoint> loadFrontendEndpoints() throws IOException {
        Path modulesDir = findFrontendModulesDir();
        if (modulesDir != null) {
            return parseFromFrontendModules(modulesDir);
        }

        Path manifestPath = findManifestPath();
        if (manifestPath != null) {
            return parseFromManifest(manifestPath);
        }

        throw new IllegalStateException(
                "Frontend API modules not found. Set -Dfrontend.api.modules.dir=<path> "
                        + "or provide docs/contracts/frontend-api-manifest.json"
        );
    }

    private Set<String> loadBackendRouteSet() throws Exception {
        Path controllerDir = findControllerDir();
        if (controllerDir == null) {
            throw new IllegalStateException("Cannot locate controller directory under promanage-api/src/main/java");
        }

        List<Path> controllerFiles;
        try (var stream = Files.list(controllerDir)) {
            controllerFiles = stream
                    .filter(path -> path.toString().endsWith(".java"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .collect(Collectors.toList());
        }

        Set<String> routes = new LinkedHashSet<>();
        for (Path file : controllerFiles) {
            String simpleName = file.getFileName().toString().replace(".java", "");
            String className = "com.promanage.api.controller." + simpleName;
            Class<?> controllerClass = Class.forName(className);

            RequestMapping classMapping = controllerClass.getAnnotation(RequestMapping.class);
            String[] classPaths = extractPaths(classMapping);

            for (Method method : controllerClass.getDeclaredMethods()) {
                addRoutes(routes, classPaths, method, method.getAnnotation(GetMapping.class), "GET");
                addRoutes(routes, classPaths, method, method.getAnnotation(PostMapping.class), "POST");
                addRoutes(routes, classPaths, method, method.getAnnotation(PutMapping.class), "PUT");
                addRoutes(routes, classPaths, method, method.getAnnotation(DeleteMapping.class), "DELETE");
                addRoutes(routes, classPaths, method, method.getAnnotation(PatchMapping.class), "PATCH");

                RequestMapping mapping = method.getAnnotation(RequestMapping.class);
                if (mapping != null) {
                    String[] methodPaths = extractPaths(mapping);
                    RequestMethod[] methods = mapping.method();
                    if (methods.length == 0) {
                        methods = new RequestMethod[]{RequestMethod.GET, RequestMethod.POST, RequestMethod.PUT, RequestMethod.DELETE, RequestMethod.PATCH};
                    }
                    for (RequestMethod requestMethod : methods) {
                        addRouteVariants(routes, classPaths, methodPaths, requestMethod.name());
                    }
                }
            }
        }

        return routes;
    }

    private void addRoutes(Set<String> routes,
                           String[] classPaths,
                           Method method,
                           Object mappingAnnotation,
                           String httpMethod) {
        if (mappingAnnotation == null) {
            return;
        }

        String[] methodPaths;
        if (mappingAnnotation instanceof GetMapping) {
            methodPaths = extractPaths((GetMapping) mappingAnnotation);
        } else if (mappingAnnotation instanceof PostMapping) {
            methodPaths = extractPaths((PostMapping) mappingAnnotation);
        } else if (mappingAnnotation instanceof PutMapping) {
            methodPaths = extractPaths((PutMapping) mappingAnnotation);
        } else if (mappingAnnotation instanceof DeleteMapping) {
            methodPaths = extractPaths((DeleteMapping) mappingAnnotation);
        } else if (mappingAnnotation instanceof PatchMapping) {
            methodPaths = extractPaths((PatchMapping) mappingAnnotation);
        } else {
            methodPaths = new String[]{""};
        }

        addRouteVariants(routes, classPaths, methodPaths, httpMethod);
    }

    private void addRouteVariants(Set<String> routes, String[] classPaths, String[] methodPaths, String method) {
        String[] classPathVariants = classPaths.length == 0 ? new String[]{""} : classPaths;
        String[] methodPathVariants = methodPaths.length == 0 ? new String[]{""} : methodPaths;

        for (String classPath : classPathVariants) {
            for (String methodPath : methodPathVariants) {
                String fullPath = normalizePath(joinPath(classPath, methodPath));
                if (!fullPath.startsWith("/api/")) {
                    continue;
                }
                routes.add(routeKey(method, fullPath));
            }
        }
    }

    private String[] extractPaths(RequestMapping mapping) {
        if (mapping == null) {
            return new String[]{""};
        }
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private String[] extractPaths(GetMapping mapping) {
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private String[] extractPaths(PostMapping mapping) {
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private String[] extractPaths(PutMapping mapping) {
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private String[] extractPaths(DeleteMapping mapping) {
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private String[] extractPaths(PatchMapping mapping) {
        if (mapping.path().length > 0) {
            return mapping.path();
        }
        if (mapping.value().length > 0) {
            return mapping.value();
        }
        return new String[]{""};
    }

    private Path findFrontendModulesDir() {
        String explicit = System.getProperty("frontend.api.modules.dir");
        if (explicit != null && !explicit.isBlank()) {
            Path configured = Paths.get(explicit).toAbsolutePath().normalize();
            if (Files.isDirectory(configured)) {
                return configured;
            }
        }

        Path cwd = Paths.get("").toAbsolutePath().normalize();
        List<Path> candidates = List.of(
                cwd.resolve("../promanage-frontend-react/src/api/modules").normalize(),
                cwd.resolve("../../promanage-frontend-react/src/api/modules").normalize(),
                cwd.resolve("promanage-frontend-react/src/api/modules").normalize(),
                cwd.resolve("../promanage-frontend/src/api/modules").normalize(),
                cwd.resolve("../../promanage-frontend/src/api/modules").normalize(),
                cwd.resolve("promanage-frontend/src/api/modules").normalize()
        );

        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private Path findManifestPath() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        List<Path> candidates = List.of(
                cwd.resolve("docs/contracts/frontend-api-manifest.json").normalize(),
                cwd.resolve("../docs/contracts/frontend-api-manifest.json").normalize()
        );

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private Path findControllerDir() {
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        List<Path> candidates = List.of(
                cwd.resolve("src/main/java/com/promanage/api/controller").normalize(),
                cwd.resolve("../promanage-api/src/main/java/com/promanage/api/controller").normalize()
        );

        for (Path candidate : candidates) {
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private List<ApiEndpoint> parseFromFrontendModules(Path modulesDir) throws IOException {
        List<Path> files;
        try (var stream = Files.list(modulesDir)) {
            files = stream
                    .filter(path -> path.toString().endsWith(".ts"))
                    .filter(path -> !path.getFileName().toString().contains(".test."))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .collect(Collectors.toList());
        }

        List<ApiEndpoint> endpoints = new ArrayList<>();
        for (Path file : files) {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            Matcher matcher = API_CALL_PATTERN.matcher(content);
            while (matcher.find()) {
                String method = toHttpMethod(matcher.group(1));
                String rawPath = matcher.group(3);
                if (!rawPath.startsWith("/api/")) {
                    continue;
                }
                String normalizedPath = normalizePath(rawPath.replaceAll("\\$\\{[^}]+}", "{id}"));
                int line = 1 + (int) content.substring(0, matcher.start()).chars().filter(ch -> ch == '\n').count();
                endpoints.add(new ApiEndpoint(method, normalizedPath, file.getFileName() + ":" + line));
            }
        }

        return deduplicate(endpoints);
    }

    private List<ApiEndpoint> parseFromManifest(Path manifestPath) throws IOException {
        List<Map<String, String>> raw = objectMapper.readValue(
                Files.readString(manifestPath, StandardCharsets.UTF_8),
                new TypeReference<>() {
                }
        );
        List<ApiEndpoint> endpoints = new ArrayList<>();
        for (Map<String, String> item : raw) {
            String method = item.getOrDefault("method", "").trim().toUpperCase();
            String path = normalizePath(item.getOrDefault("path", "").trim());
            String source = item.getOrDefault("source", "manifest");
            if (method.isEmpty() || path.isEmpty()) {
                continue;
            }
            endpoints.add(new ApiEndpoint(method, path, source));
        }
        return deduplicate(endpoints);
    }

    private List<ApiEndpoint> deduplicate(List<ApiEndpoint> endpoints) {
        Set<String> seen = new LinkedHashSet<>();
        List<ApiEndpoint> deduped = new ArrayList<>();
        for (ApiEndpoint endpoint : endpoints) {
            String key = routeKey(endpoint.method(), endpoint.pathTemplate());
            if (seen.add(key)) {
                deduped.add(endpoint);
            }
        }
        return deduped;
    }

    private String toHttpMethod(String methodCall) {
        switch (methodCall) {
            case "get":
                return "GET";
            case "post":
                return "POST";
            case "put":
                return "PUT";
            case "del":
                return "DELETE";
            default:
                throw new IllegalArgumentException("Unsupported method call: " + methodCall);
        }
    }

    private String joinPath(String base, String child) {
        String left = base == null ? "" : base.trim();
        String right = child == null ? "" : child.trim();

        if (left.isEmpty()) {
            return right.isEmpty() ? "/" : right;
        }
        if (right.isEmpty()) {
            return left;
        }

        if (left.endsWith("/") && right.startsWith("/")) {
            return left + right.substring(1);
        }
        if (!left.endsWith("/") && !right.startsWith("/")) {
            return left + "/" + right;
        }
        return left + right;
    }

    private String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        String normalized = path.trim().replaceAll("//+", "/");
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        if (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        normalized = normalized.replaceAll("\\{[^/}]+}", "{id}");
        return normalized;
    }

    private String routeKey(String method, String path) {
        return method + " " + normalizePath(path);
    }

    private void writeDiffReport(List<ApiEndpoint> frontendEndpoints,
                                 Set<String> backendRouteSet,
                                 List<EndpointMismatch> mismatches) throws IOException {
        Path targetDir = Paths.get("target");
        Files.createDirectories(targetDir);

        Path markdown = targetDir.resolve("frontend-backend-diff.md");
        StringBuilder md = new StringBuilder();
        md.append("# Frontend-Backend Contract Diff\n\n");
        md.append("- Generated at: ").append(OffsetDateTime.now()).append("\n");
        md.append("- Frontend endpoints scanned: ").append(frontendEndpoints.size()).append("\n");
        md.append("- Backend routes scanned: ").append(backendRouteSet.size()).append("\n");
        md.append("- Mismatch count: ").append(mismatches.size()).append("\n\n");

        if (mismatches.isEmpty()) {
            md.append("✅ No contract mismatch found.\n");
        } else {
            md.append("## Mismatches\n\n");
            md.append("| Method | Path | Source |\n");
            md.append("|---|---|---|\n");
            for (EndpointMismatch mismatch : mismatches) {
                md.append("| ").append(mismatch.method())
                        .append(" | ").append(mismatch.path())
                        .append(" | ").append(mismatch.source())
                        .append(" |\n");
            }
        }

        Files.writeString(markdown, md.toString(), StandardCharsets.UTF_8);

        Path json = targetDir.resolve("frontend-backend-diff.json");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("generatedAt", OffsetDateTime.now().toString());
        payload.put("totalFrontendEndpoints", frontendEndpoints.size());
        payload.put("totalBackendRoutes", backendRouteSet.size());
        payload.put("mismatchCount", mismatches.size());
        payload.put("mismatches", mismatches);
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(json.toFile(), payload);
    }

    private record ApiEndpoint(String method, String pathTemplate, String source) {
    }

    private record EndpointMismatch(String method, String path, String source) {
    }
}
