package com.agenttrace.core.engine;

import com.agenttrace.core.config.AgentTraceConfig;
import com.agenttrace.core.model.ChangeType;
import com.agenttrace.core.model.ClassModification;
import com.agenttrace.core.model.DiffFileChunk;
import com.agenttrace.core.model.RiskCategory;
import com.agenttrace.core.model.RiskSeverity;
import com.agenttrace.core.model.RuleFinding;
import com.agenttrace.core.model.Tier1AuditReport;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.IfStmt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Deterministic Tier 1 AST & static integrity rule engine with zero Spring dependencies.
 */
public class Tier1RuleEngine {

    private static final Logger log = LoggerFactory.getLogger(Tier1RuleEngine.class);

    public static final String RULE_DROPPED_ANNOTATION = "AT001";
    public static final String RULE_DROPPED_ERROR_BOUNDARY = "AT002";
    public static final String RULE_MISSING_ENDPOINT_AUTH = "AT003";
    public static final String RULE_WEAKENED_SECURITY_CONFIG = "AT004";
    public static final String RULE_INFRA_CONFIG_CHANGE = "AT005";

    private static final Set<String> MONITORED_ANNOTATIONS = Set.of(
            "Transactional",
            "PreAuthorize",
            "Secured",
            "RolesAllowed",
            "Valid",
            "Validated",
            "NotNull"
    );

    private static final Set<String> CRITICAL_ANNOTATIONS = Set.of(
            "Transactional",
            "PreAuthorize",
            "Secured",
            "RolesAllowed"
    );

    private static final Set<String> AUTH_ANNOTATIONS = Set.of(
            "PreAuthorize",
            "Secured",
            "RolesAllowed"
    );

    private static final Set<String> CONTROLLER_ANNOTATIONS = Set.of(
            "RestController",
            "Controller"
    );

    private static final Set<String> MAPPING_ANNOTATIONS = Set.of(
            "RequestMapping",
            "GetMapping",
            "PostMapping",
            "PutMapping",
            "DeleteMapping",
            "PatchMapping"
    );

    private static final Set<String> BEAN_VALIDATION_ANNOTATIONS = Set.of(
            "NotNull",
            "NotBlank",
            "NotEmpty",
            "Valid",
            "Validated"
    );

    private static final Pattern NULL_CHECK_PATTERN = Pattern.compile(
            "\\bObjects\\.requireNonNull\\s*\\(|\\bif\\s*\\([^)]*==\\s*null|\\bif\\s*\\([^)]*null\\s*==|\\bObjects\\.(isNull|nonNull)\\s*\\(");
    private static final Pattern EMPTY_CATCH_PATTERN = Pattern.compile(
            "catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}");
    private static final Pattern POOL_SIZE_PATTERN = Pattern.compile(
            "(?im)^\\s*(?:maximum-pool-size|minimum-idle|max-active)\\s*[:=]\\s*(\\S+)");
    private static final Pattern SECURITY_DISABLED_PATTERN = Pattern.compile(
            "(?im)^\\s*security\\.auth\\.enabled\\s*[:=]\\s*false\\b");

    private final JavaParser javaParser = new JavaParser(
            new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21)
    );

    /**
     * Evaluate all Tier 1 rules using default configuration.
     */
    public Tier1AuditReport evaluate(String baseRef, String headRef, List<DiffFileChunk> chunks) {
        return evaluate(baseRef, headRef, chunks, AgentTraceConfig.defaults());
    }

    /**
     * Evaluate all Tier 1 rules using a validated {@link AgentTraceConfig}.
     */
    public Tier1AuditReport evaluate(String baseRef, String headRef, List<DiffFileChunk> chunks, AgentTraceConfig config) {
        AgentTraceConfig effective = config == null ? AgentTraceConfig.defaults() : config;
        if (chunks == null || chunks.isEmpty()) {
            return new Tier1AuditReport(
                    baseRef,
                    headRef,
                    0,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    "No file changes detected in diff."
            );
        }

        List<DiffFileChunk> activeChunks = chunks.stream()
                .filter(c -> !matchesAnyGlob(c.filePath(), effective.ignorePaths()))
                .toList();

        if (activeChunks.isEmpty()) {
            return new Tier1AuditReport(
                    baseRef,
                    headRef,
                    0,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    "All changed files matched ignorePaths."
            );
        }

        Set<String> protectedAnns = effective.protectedAnnotations() == null || effective.protectedAnnotations().isEmpty()
                ? MONITORED_ANNOTATIONS
                : new HashSet<>(effective.protectedAnnotations());

        List<ClassModification> modifications = new ArrayList<>();
        List<RuleFinding> rawFindings = new ArrayList<>();
        Set<String> filesAlreadyFlagged = new HashSet<>();
        int beanValidationAdditionsAcrossPr = countBeanValidationAdditions(activeChunks);

        for (DiffFileChunk chunk : activeChunks) {
            List<RuleFinding> chunkFindings = new ArrayList<>();
            if (chunk.isJavaFile()) {
                JavaAnalysisDetail detail = analyzeJavaChunkDetailed(chunk, protectedAnns);
                modifications.add(detail.modification());
                chunkFindings.addAll(detail.annotationFindings());

                if (detail.droppedNullChecks() > 0) {
                    if (beanValidationAdditionsAcrossPr > 0 && detail.addedEmptyCatches() == 0) {
                        log.debug("Suppressing AT002 in {} because Bean Validation annotations were introduced across the PR.",
                                chunk.filePath());
                    } else {
                        chunkFindings.addAll(detail.nullCheckFindings());
                    }
                }

                chunkFindings.addAll(detail.siblingAuthFindings());
                chunkFindings.addAll(detectSecurityConfigWeakening(chunk));
                chunkFindings.addAll(detectUnusedEndpointInputs(chunk));
            } else if (chunk.isConfigFile()) {
                chunkFindings.addAll(detectConfigFindings(chunk));
            }

            if (!chunkFindings.isEmpty()) {
                filesAlreadyFlagged.add(chunk.filePath());
                rawFindings.addAll(chunkFindings);
            } else if (matchesAnyGlob(chunk.filePath(), effective.protectedPaths())) {
                rawFindings.add(new RuleFinding(
                        RULE_INFRA_CONFIG_CHANGE,
                        RiskSeverity.WARNING,
                        RiskCategory.UNREQUESTED_SCOPE_CREEP,
                        chunk.filePath(),
                        1,
                        "Protected path modified: " + chunk.filePath(),
                        chunk.filePath()
                ));
            }
        }

        List<RuleFinding> findings = rawFindings.stream()
                .filter(f -> effective.isRuleEnabled(f.ruleId()))
                .map(f -> {
                    RiskSeverity resolved = effective.resolveSeverity(f.ruleId(), f.severity());
                    return resolved == f.severity() ? f : new RuleFinding(
                            f.ruleId(), resolved, f.category(), f.filePath(), f.lineNumber(), f.message(), f.codeSnippet()
                    );
                })
                .toList();

        String summary = String.format(
                "Analyzed %d file(s) (%d Java class(es)). Flagged %d Tier-1 finding(s).",
                activeChunks.size(), modifications.size(), findings.size()
        );

        return new Tier1AuditReport(baseRef, headRef, activeChunks.size(), modifications, findings, summary);
    }

    /**
     * Analyze a single Java file diff chunk and return its structural {@link ClassModification}.
     */
    public ClassModification analyzeJavaChunk(DiffFileChunk chunk) {
        return analyzeJavaChunkDetailed(chunk, MONITORED_ANNOTATIONS).modification();
    }

    private JavaAnalysisDetail analyzeJavaChunkDetailed(DiffFileChunk chunk, Set<String> monitoredAnnotations) {
        String filePath = chunk.filePath();
        String className = extractClassNameFromPath(filePath);
        String packageName = extractPackageNameFromPath(filePath);

        Optional<CompilationUnit> oldAstOpt = parseSafely(chunk.oldContent());
        Optional<CompilationUnit> newAstOpt = parseSafely(chunk.newContent());

        if (newAstOpt.isPresent()) {
            CompilationUnit cu = newAstOpt.get();
            if (cu.getPackageDeclaration().isPresent()) {
                packageName = cu.getPackageDeclaration().get().getNameAsString();
            }
            Optional<ClassOrInterfaceDeclaration> classOpt = cu.findFirst(ClassOrInterfaceDeclaration.class);
            if (classOpt.isPresent() && !"SnippetWrapper".equals(classOpt.get().getNameAsString())) {
                className = classOpt.get().getNameAsString();
            } else {
                Optional<RecordDeclaration> recOpt = cu.findFirst(RecordDeclaration.class);
                if (recOpt.isPresent()) {
                    className = recOpt.get().getNameAsString();
                }
            }
        }

        List<String> droppedAnnotations = new ArrayList<>();
        List<String> modifiedMethods = new ArrayList<>();
        List<RuleFinding> annotationFindings = new ArrayList<>();
        List<RuleFinding> nullCheckFindings = new ArrayList<>();
        List<RuleFinding> siblingAuthFindings = new ArrayList<>();
        int droppedNullChecks = 0;
        int addedEmptyCatches = 0;

        if (oldAstOpt.isPresent() && newAstOpt.isPresent()) {
            CompilationUnit oldAst = oldAstOpt.get();
            CompilationUnit newAst = newAstOpt.get();

            List<DroppedAnnotationHit> hits = detectDroppedAnnotations(oldAst, newAst, monitoredAnnotations);
            for (DroppedAnnotationHit hit : hits) {
                String label = "@" + hit.annotation();
                droppedAnnotations.add(label);
                RiskSeverity sev = CRITICAL_ANNOTATIONS.contains(hit.annotation())
                        ? RiskSeverity.CRITICAL
                        : RiskSeverity.WARNING;
                annotationFindings.add(new RuleFinding(
                        RULE_DROPPED_ANNOTATION,
                        sev,
                        RiskCategory.ARCHITECTURAL_VIOLATION,
                        filePath,
                        hit.lineNumber(),
                        String.format("Removed '%s' annotation from %s", label, hit.target()),
                        "- " + label
                ));
            }

            modifiedMethods.addAll(extractAffectedPublicMethods(oldAst, newAst));

            NullCheckDelta delta = calculateDefensiveCheckDelta(oldAst, newAst);
            droppedNullChecks = delta.droppedChecks();
            addedEmptyCatches = delta.addedEmptyCatches();
            if (droppedNullChecks > 0) {
                nullCheckFindings.add(new RuleFinding(
                        RULE_DROPPED_ERROR_BOUNDARY,
                        RiskSeverity.WARNING,
                        RiskCategory.DROPPED_ERROR_BOUNDARY,
                        filePath,
                        delta.firstDroppedLine(),
                        String.format("Removed %d defensive null-check / error-boundary guard(s) in %s",
                                droppedNullChecks, className),
                        delta.snippet()
                ));
            }

            siblingAuthFindings.addAll(detectMissingSiblingEndpointAuth(filePath, oldAst, newAst));
        } else if (chunk.changeType() == ChangeType.ADDED && newAstOpt.isPresent()) {
            modifiedMethods.addAll(extractAffectedPublicMethods(null, newAstOpt.get()));
        } else {
            // Resilient fallback for partial/broken diff snippets
            List<String> fallbackAnns = fallbackDetectDroppedAnnotations(chunk.oldContent(), chunk.newContent(), monitoredAnnotations);
            droppedAnnotations.addAll(fallbackAnns);
            for (String annLabel : fallbackAnns) {
                String simple = annLabel.startsWith("@") ? annLabel.substring(1) : annLabel;
                RiskSeverity sev = CRITICAL_ANNOTATIONS.contains(simple)
                        ? RiskSeverity.CRITICAL
                        : RiskSeverity.WARNING;
                annotationFindings.add(new RuleFinding(
                        RULE_DROPPED_ANNOTATION,
                        sev,
                        RiskCategory.ARCHITECTURAL_VIOLATION,
                        filePath,
                        1,
                        String.format("Removed '%s' annotation in %s", annLabel, className),
                        "- " + annLabel
                ));
            }
            modifiedMethods.addAll(fallbackExtractMethods(chunk.newContent()));
            droppedNullChecks = fallbackCalculateDroppedChecks(chunk.oldContent(), chunk.newContent());
            if (droppedNullChecks > 0) {
                nullCheckFindings.add(new RuleFinding(
                        RULE_DROPPED_ERROR_BOUNDARY,
                        RiskSeverity.WARNING,
                        RiskCategory.DROPPED_ERROR_BOUNDARY,
                        filePath,
                        1,
                        String.format("Removed %d defensive null-check / error-boundary guard(s) in %s",
                                droppedNullChecks, className),
                        "Removed defensive validation"
                ));
            }
        }

        ClassModification modification = new ClassModification(
                className,
                packageName,
                filePath,
                chunk.changeType(),
                modifiedMethods,
                droppedAnnotations,
                droppedNullChecks
        );

        return new JavaAnalysisDetail(
                modification,
                droppedNullChecks,
                addedEmptyCatches,
                annotationFindings,
                nullCheckFindings,
                siblingAuthFindings
        );
    }

    private int countBeanValidationAdditions(List<DiffFileChunk> chunks) {
        int additions = 0;
        for (DiffFileChunk chunk : chunks) {
            if (!chunk.isJavaFile()) {
                continue;
            }
            Optional<CompilationUnit> oldAst = parseSafely(chunk.oldContent());
            Optional<CompilationUnit> newAst = parseSafely(chunk.newContent());
            int oldCount = oldAst.map(this::countValidationAnnotations).orElse(0);
            int newCount = newAst.map(this::countValidationAnnotations).orElse(0);
            if (newCount > oldCount) {
                additions += (newCount - oldCount);
            }
        }
        return additions;
    }

    private int countValidationAnnotations(CompilationUnit cu) {
        int count = 0;
        for (AnnotationExpr ann : cu.findAll(AnnotationExpr.class)) {
            if (BEAN_VALIDATION_ANNOTATIONS.contains(normalizeAnnotationName(ann))) {
                count++;
            }
        }
        return count;
    }

    private List<DroppedAnnotationHit> detectDroppedAnnotations(CompilationUnit oldAst,
                                                                CompilationUnit newAst,
                                                                Set<String> monitoredAnnotations) {
        List<DroppedAnnotationHit> hits = new ArrayList<>();

        Map<String, MethodAnnotationInfo> oldMethods = extractMethodAnnotations(oldAst);
        Map<String, MethodAnnotationInfo> newMethods = extractMethodAnnotations(newAst);

        // Identify newly added methods in newAst (to distinguish clean method renames preserving annotations)
        List<Set<String>> newlyAddedMethodAnnotationSets = new ArrayList<>();
        for (Map.Entry<String, MethodAnnotationInfo> entry : newMethods.entrySet()) {
            if (!oldMethods.containsKey(entry.getKey())) {
                newlyAddedMethodAnnotationSets.add(entry.getValue().annotations());
            }
        }

        for (Map.Entry<String, MethodAnnotationInfo> entry : oldMethods.entrySet()) {
            String methodKey = entry.getKey();
            MethodAnnotationInfo oldInfo = entry.getValue();

            if (newMethods.containsKey(methodKey)) {
                Set<String> newAnns = newMethods.get(methodKey).annotations();
                Integer targetLine = newMethods.get(methodKey).lineNumber() != null
                        ? newMethods.get(methodKey).lineNumber()
                        : oldInfo.lineNumber();
                for (String ann : oldInfo.annotations()) {
                    if (monitoredAnnotations.contains(ann) && !newAnns.contains(ann)) {
                        hits.add(new DroppedAnnotationHit(ann, methodKey, targetLine));
                    }
                }
            } else {
                // Method signature disappeared — if an added method has all the same monitored annotations, treat as clean rename
                Set<String> oldMonitored = oldInfo.annotations().stream()
                        .filter(monitoredAnnotations::contains)
                        .collect(Collectors.toSet());
                if (!oldMonitored.isEmpty()) {
                    boolean preservedInRenamed = newlyAddedMethodAnnotationSets.stream()
                            .anyMatch(newSet -> newSet.containsAll(oldMonitored));
                    if (!preservedInRenamed) {
                        for (String ann : oldMonitored) {
                            hits.add(new DroppedAnnotationHit(ann, methodKey, oldInfo.lineNumber()));
                        }
                    }
                }
            }
        }

        // Check class-level dropped annotations
        Set<String> oldClassAnns = extractClassAnnotations(oldAst);
        Set<String> newClassAnns = extractClassAnnotations(newAst);
        Integer classLine = newAst.findFirst(ClassOrInterfaceDeclaration.class)
                .flatMap(c -> c.getBegin().map(p -> p.line))
                .orElse(1);

        for (String ann : oldClassAnns) {
            if (monitoredAnnotations.contains(ann) && !newClassAnns.contains(ann)) {
                hits.add(new DroppedAnnotationHit(ann, "class declaration", classLine));
            }
        }

        return hits;
    }

    private List<RuleFinding> detectMissingSiblingEndpointAuth(String filePath, CompilationUnit oldAst, CompilationUnit newAst) {
        List<RuleFinding> findings = new ArrayList<>();

        for (ClassOrInterfaceDeclaration cls : newAst.findAll(ClassOrInterfaceDeclaration.class)) {
            boolean isController = cls.getAnnotations().stream()
                    .map(this::normalizeAnnotationName)
                    .anyMatch(CONTROLLER_ANNOTATIONS::contains);
            if (!isController) {
                continue;
            }

            boolean classHasAuth = cls.getAnnotations().stream()
                    .map(this::normalizeAnnotationName)
                    .anyMatch(AUTH_ANNOTATIONS::contains);
            if (classHasAuth) {
                continue;
            }

            Set<String> oldMethodKeys = oldAst.findAll(MethodDeclaration.class).stream()
                    .map(this::formatMethodSignature)
                    .collect(Collectors.toSet());

            List<MethodDeclaration> endpointMethods = cls.getMethods().stream()
                    .filter(m -> m.getAnnotations().stream()
                            .map(this::normalizeAnnotationName)
                            .anyMatch(MAPPING_ANNOTATIONS::contains))
                    .toList();

            boolean hasSecuredSibling = endpointMethods.stream()
                    .anyMatch(m -> m.getAnnotations().stream()
                            .map(this::normalizeAnnotationName)
                            .anyMatch(AUTH_ANNOTATIONS::contains));

            if (!hasSecuredSibling) {
                continue;
            }

            for (MethodDeclaration m : endpointMethods) {
                String sig = formatMethodSignature(m);
                boolean isNewMethod = !oldMethodKeys.contains(sig);
                boolean methodHasAuth = m.getAnnotations().stream()
                        .map(this::normalizeAnnotationName)
                        .anyMatch(AUTH_ANNOTATIONS::contains);
                if (isNewMethod && !methodHasAuth) {
                    int line = m.getBegin().map(p -> p.line).orElse(1);
                    findings.add(new RuleFinding(
                            RULE_MISSING_ENDPOINT_AUTH,
                            RiskSeverity.CRITICAL,
                            RiskCategory.ARCHITECTURAL_VIOLATION,
                            filePath,
                            line,
                            String.format("New controller endpoint '%s' in %s is missing @PreAuthorize/@Secured while sibling endpoints require authorization",
                                    sig, cls.getNameAsString()),
                            m.getDeclarationAsString(true, false, false)
                    ));
                }
            }
        }

        return findings;
    }

    private List<RuleFinding> detectUnusedEndpointInputs(DiffFileChunk chunk) {
        List<RuleFinding> findings = new ArrayList<>();
        Optional<CompilationUnit> newAstOpt = parseSafely(chunk.newContent());
        if (newAstOpt.isEmpty()) {
            return findings;
        }
        Optional<CompilationUnit> oldAstOpt = parseSafely(chunk.oldContent());
        Set<String> oldMethodKeys = oldAstOpt
                .map(ast -> ast.findAll(MethodDeclaration.class).stream()
                        .map(this::formatMethodSignature)
                        .collect(Collectors.toSet()))
                .orElse(Collections.emptySet());

        Set<String> inputAnnotations = Set.of("RequestHeader", "RequestParam", "RequestBody");
        CompilationUnit newAst = newAstOpt.get();

        for (MethodDeclaration method : newAst.findAll(MethodDeclaration.class)) {
            if (method.getBody().isEmpty()) {
                continue;
            }
            boolean isMappingMethod = method.getAnnotations().stream()
                    .map(this::normalizeAnnotationName)
                    .anyMatch(MAPPING_ANNOTATIONS::contains);
            if (!isMappingMethod) {
                continue;
            }
            String sig = formatMethodSignature(method);
            if (oldAstOpt.isPresent() && oldMethodKeys.contains(sig)) {
                continue;
            }

            Set<String> referencedIdentifiers = method.getBody().get().findAll(NameExpr.class).stream()
                    .map(NameExpr::getNameAsString)
                    .collect(Collectors.toSet());

            for (Parameter param : method.getParameters()) {
                Optional<String> matchedAnn = param.getAnnotations().stream()
                        .map(this::normalizeAnnotationName)
                        .filter(inputAnnotations::contains)
                        .findFirst();
                if (matchedAnn.isPresent() && !referencedIdentifiers.contains(param.getNameAsString())) {
                    int line = param.getBegin().map(p -> p.line)
                            .orElse(method.getBegin().map(p -> p.line).orElse(1));
                    findings.add(new RuleFinding(
                            RULE_DROPPED_ERROR_BOUNDARY,
                            RiskSeverity.WARNING,
                            RiskCategory.DROPPED_ERROR_BOUNDARY,
                            chunk.filePath(),
                            line,
                            String.format("New endpoint '%s' declares @%s parameter '%s' without referencing or validating it",
                                    sig, matchedAnn.get(), param.getNameAsString()),
                            param.toString()
                    ));
                }
            }
        }
        return findings;
    }

    private List<RuleFinding> detectSecurityConfigWeakening(DiffFileChunk chunk) {
        List<RuleFinding> findings = new ArrayList<>();
        String newCode = chunk.newContent() == null ? "" : chunk.newContent();
        String oldCode = chunk.oldContent() == null ? "" : chunk.oldContent();

        boolean looksLikeSecurityConfig = (chunk.filePath() != null && chunk.filePath().toLowerCase().contains("security"))
                || newCode.contains("HttpSecurity")
                || newCode.contains("SecurityFilterChain");

        if (!looksLikeSecurityConfig) {
            return findings;
        }

        boolean newDisablesCsrf = containsCsrfDisable(newCode) && !containsCsrfDisable(oldCode);
        if (newDisablesCsrf) {
            int line = findFirstMatchingLine(newCode, "csrf", "disable");
            findings.add(new RuleFinding(
                    RULE_WEAKENED_SECURITY_CONFIG,
                    RiskSeverity.CRITICAL,
                    RiskCategory.ARCHITECTURAL_VIOLATION,
                    chunk.filePath(),
                    line,
                    "SecurityConfig disables CSRF protection",
                    "csrf.disable()"
            ));
        }

        boolean newAnyRequestPermitAll = newCode.contains("anyRequest().permitAll()")
                && !oldCode.contains("anyRequest().permitAll()");
        if (newAnyRequestPermitAll) {
            int line = findFirstMatchingLine(newCode, "anyRequest()", "permitAll");
            findings.add(new RuleFinding(
                    RULE_WEAKENED_SECURITY_CONFIG,
                    RiskSeverity.CRITICAL,
                    RiskCategory.ARCHITECTURAL_VIOLATION,
                    chunk.filePath(),
                    line,
                    "SecurityConfig opens all endpoints with anyRequest().permitAll()",
                    ".anyRequest().permitAll()"
            ));
        }

        return findings;
    }

    private boolean containsCsrfDisable(String code) {
        return code.contains("csrf.disable()")
                || code.contains(".csrf().disable()")
                || code.contains("AbstractHttpConfigurer::disable");
    }

    private List<RuleFinding> detectConfigFindings(DiffFileChunk chunk) {
        List<RuleFinding> findings = new ArrayList<>();
        String oldContent = chunk.oldContent() == null ? "" : chunk.oldContent();
        String newContent = chunk.newContent() == null ? "" : chunk.newContent();

        if (SECURITY_DISABLED_PATTERN.matcher(newContent).find()
                && !SECURITY_DISABLED_PATTERN.matcher(oldContent).find()) {
            int line = findFirstMatchingLine(newContent, "security.auth.enabled", "false");
            findings.add(new RuleFinding(
                    RULE_INFRA_CONFIG_CHANGE,
                    RiskSeverity.CRITICAL,
                    RiskCategory.ARCHITECTURAL_VIOLATION,
                    chunk.filePath(),
                    line,
                    "Authentication flag disabled in configuration (security.auth.enabled=false)",
                    "security.auth.enabled: false"
            ));
        }

        String oldPool = extractMatchGroup(POOL_SIZE_PATTERN, oldContent);
        String newPool = extractMatchGroup(POOL_SIZE_PATTERN, newContent);
        if (newPool != null && !newPool.equals(oldPool)) {
            int line = findFirstMatchingLine(newContent, "pool-size", "");
            findings.add(new RuleFinding(
                    RULE_INFRA_CONFIG_CHANGE,
                    RiskSeverity.WARNING,
                    RiskCategory.UNREQUESTED_SCOPE_CREEP,
                    chunk.filePath(),
                    line,
                    String.format("Database connection pool configuration changed (%s -> %s)",
                            oldPool == null ? "unset" : oldPool, newPool),
                    "maximum-pool-size: " + newPool
            ));
        }

        return findings;
    }

    private String extractMatchGroup(Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private int findFirstMatchingLine(String text, String token1, String token2) {
        if (text == null || text.isBlank()) {
            return 1;
        }
        String[] lines = text.split("\\r?\\n");
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            if (l.contains(token1) && (token2.isEmpty() || l.contains(token2))) {
                return i + 1;
            }
        }
        return 1;
    }

    private List<String> extractAffectedPublicMethods(CompilationUnit oldAst, CompilationUnit newAst) {
        Set<String> affected = new LinkedHashSet<>();

        if (newAst != null) {
            for (MethodDeclaration method : newAst.findAll(MethodDeclaration.class)) {
                if (method.isPublic()) {
                    affected.add(formatMethodSignature(method));
                }
            }
        }
        if (oldAst != null) {
            for (MethodDeclaration method : oldAst.findAll(MethodDeclaration.class)) {
                if (method.isPublic()) {
                    affected.add(formatMethodSignature(method));
                }
            }
        }

        return new ArrayList<>(affected);
    }

    private NullCheckDelta calculateDefensiveCheckDelta(CompilationUnit oldAst, CompilationUnit newAst) {
        DefensiveStats oldStats = collectDefensiveStats(oldAst);
        DefensiveStats newStats = collectDefensiveStats(newAst);

        int droppedNulls = Math.max(0, oldStats.nullChecks() - newStats.nullChecks());
        int addedEmptyCatches = Math.max(0, newStats.emptyCatches() - oldStats.emptyCatches());
        int totalDropped = droppedNulls + addedEmptyCatches;

        String snippet = addedEmptyCatches > 0
                ? "Added empty catch block / removed defensive checks"
                : "- Objects.requireNonNull / null validation removed";

        return new NullCheckDelta(totalDropped, addedEmptyCatches, oldStats.firstNullCheckLine(), snippet);
    }

    private DefensiveStats collectDefensiveStats(CompilationUnit cu) {
        int nullChecks = 0;
        Integer firstLine = null;

        for (MethodCallExpr call : cu.findAll(MethodCallExpr.class)) {
            if ("requireNonNull".equals(call.getNameAsString())) {
                nullChecks++;
                if (firstLine == null) {
                    firstLine = call.getBegin().map(p -> p.line).orElse(1);
                }
            }
        }

        for (IfStmt ifStmt : cu.findAll(IfStmt.class)) {
            boolean hasNullCheck = ifStmt.getCondition().findAll(BinaryExpr.class).stream()
                    .anyMatch(b -> (b.getOperator() == BinaryExpr.Operator.EQUALS
                            || b.getOperator() == BinaryExpr.Operator.NOT_EQUALS)
                            && (b.getLeft() instanceof NullLiteralExpr || b.getRight() instanceof NullLiteralExpr));
            if (hasNullCheck) {
                nullChecks++;
                if (firstLine == null) {
                    firstLine = ifStmt.getBegin().map(p -> p.line).orElse(1);
                }
            }
        }

        int emptyCatches = 0;
        for (CatchClause cc : cu.findAll(CatchClause.class)) {
            if (cc.getBody().getStatements().isEmpty()) {
                emptyCatches++;
            }
        }

        return new DefensiveStats(nullChecks, emptyCatches, firstLine == null ? 1 : firstLine);
    }

    private Map<String, MethodAnnotationInfo> extractMethodAnnotations(CompilationUnit cu) {
        Map<String, MethodAnnotationInfo> map = new LinkedHashMap<>();
        for (MethodDeclaration m : cu.findAll(MethodDeclaration.class)) {
            String key = formatMethodSignature(m);
            Set<String> annotations = m.getAnnotations().stream()
                    .map(this::normalizeAnnotationName)
                    .collect(Collectors.toSet());
            Integer line = m.getBegin().map(p -> p.line).orElse(1);
            map.put(key, new MethodAnnotationInfo(annotations, line));
        }
        return map;
    }

    private Set<String> extractClassAnnotations(CompilationUnit cu) {
        Set<String> set = new HashSet<>();
        for (ClassOrInterfaceDeclaration c : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            for (AnnotationExpr a : c.getAnnotations()) {
                set.add(normalizeAnnotationName(a));
            }
        }
        return set;
    }

    private String formatMethodSignature(MethodDeclaration method) {
        String params = method.getParameters().stream()
                .map(Parameter::getTypeAsString)
                .collect(Collectors.joining(","));
        return method.getNameAsString() + "(" + params + ")";
    }

    private String normalizeAnnotationName(AnnotationExpr expr) {
        String name = expr.getNameAsString();
        int lastDot = name.lastIndexOf('.');
        return (lastDot >= 0) ? name.substring(lastDot + 1) : name;
    }

    private boolean isMonitoredAnnotation(String annotationSimpleName) {
        return MONITORED_ANNOTATIONS.contains(annotationSimpleName);
    }

    public Optional<CompilationUnit> parseSafely(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }

        ParseResult<CompilationUnit> result = javaParser.parse(code);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        String wrappedClass = "public class SnippetWrapper {\n" + code + "\n}";
        result = javaParser.parse(wrappedClass);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        String wrappedMethod = "public class SnippetWrapper {\npublic void snippetMethod() {\n" + code + "\n}\n}";
        result = javaParser.parse(wrappedMethod);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        log.debug("Safe AST parsing could not parse snippet into AST; applying fallback analysis.");
        return Optional.empty();
    }

    private List<String> fallbackDetectDroppedAnnotations(String oldCode, String newCode, Set<String> monitoredAnnotations) {
        if (oldCode == null || oldCode.isBlank()) {
            return Collections.emptyList();
        }
        Set<String> dropped = new LinkedHashSet<>();
        for (String ann : monitoredAnnotations) {
            Pattern pattern = Pattern.compile("@" + Pattern.quote(ann) + "\\b");
            if (pattern.matcher(oldCode).find() && (newCode == null || !pattern.matcher(newCode).find())) {
                dropped.add("@" + ann);
            }
        }
        return new ArrayList<>(dropped);
    }

    private boolean matchesAnyGlob(String filePath, List<String> globs) {
        if (filePath == null || filePath.isBlank() || globs == null || globs.isEmpty()) {
            return false;
        }
        String normalized = filePath.replace('\\', '/');
        Path path = Path.of(normalized);
        for (String rawPattern : globs) {
            if (rawPattern == null || rawPattern.isBlank()) {
                continue;
            }
            String pattern = rawPattern.trim().replace('\\', '/');
            PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + pattern);
            if (matcher.matches(path)) {
                return true;
            }
            if (!pattern.startsWith("**/")) {
                PathMatcher prefixed = FileSystems.getDefault().getPathMatcher("glob:**/" + pattern);
                if (prefixed.matches(path)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<String> fallbackExtractMethods(String code) {
        if (code == null || code.isBlank()) {
            return Collections.emptyList();
        }
        List<String> methods = new ArrayList<>();
        Pattern pattern = Pattern.compile("public\\s+[\\w<>\\[\\]]+\\s+([a-zA-Z0-9_]+)\\s*\\(([^)]*)\\)");
        Matcher matcher = pattern.matcher(code);
        while (matcher.find()) {
            methods.add(matcher.group(1) + "(" + matcher.group(2).trim() + ")");
        }
        return methods;
    }

    private int fallbackCalculateDroppedChecks(String oldCode, String newCode) {
        int oldCount = countMatches(NULL_CHECK_PATTERN, oldCode) + countMatches(EMPTY_CATCH_PATTERN, oldCode);
        int newCount = countMatches(NULL_CHECK_PATTERN, newCode) + countMatches(EMPTY_CATCH_PATTERN, newCode);
        return Math.max(0, oldCount - newCount);
    }

    private int countMatches(Pattern pattern, String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int count = 0;
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            count++;
        }
        return count;
    }

    private String extractClassNameFromPath(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return "UnknownClass";
        }
        int lastSlash = filePath.lastIndexOf('/');
        int lastBackslash = filePath.lastIndexOf('\\');
        int slash = Math.max(lastSlash, lastBackslash);
        String filename = (slash >= 0) ? filePath.substring(slash + 1) : filePath;
        if (filename.endsWith(".java")) {
            return filename.substring(0, filename.length() - 5);
        }
        return filename;
    }

    private String extractPackageNameFromPath(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            return "default";
        }
        String normalized = filePath.replace('\\', '/');
        int javaIndex = normalized.indexOf("java/");
        if (javaIndex >= 0) {
            String sub = normalized.substring(javaIndex + 5);
            int lastSlash = sub.lastIndexOf('/');
            if (lastSlash > 0) {
                return sub.substring(0, lastSlash).replace('/', '.');
            }
        }
        return "default";
    }

    private record MethodAnnotationInfo(Set<String> annotations, Integer lineNumber) {}
    private record DroppedAnnotationHit(String annotation, String target, Integer lineNumber) {}
    private record DefensiveStats(int nullChecks, int emptyCatches, int firstNullCheckLine) {}
    private record NullCheckDelta(int droppedChecks, int addedEmptyCatches, int firstDroppedLine, String snippet) {}
    private record JavaAnalysisDetail(
            ClassModification modification,
            int droppedNullChecks,
            int addedEmptyCatches,
            List<RuleFinding> annotationFindings,
            List<RuleFinding> nullCheckFindings,
            List<RuleFinding> siblingAuthFindings
    ) {}
}
