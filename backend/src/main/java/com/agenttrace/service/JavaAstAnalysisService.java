package com.agenttrace.service;

import com.agenttrace.dto.AstAnalysisResult;
import com.agenttrace.dto.DiffFileChunk;
import com.agenttrace.entity.AuditRecord;
import com.agenttrace.entity.ChangeType;
import com.agenttrace.entity.ClassModificationRecord;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.IfStmt;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Service providing JavaParser-based AST blast radius and integrity analysis on modified Java files.
 */
@Slf4j
@Service
public class JavaAstAnalysisService {

    /**
     * High-risk annotations to monitor for unauthorized removal or alteration.
     */
    private static final Set<String> MONITORED_ANNOTATIONS = Set.of(
            "Transactional",
            "PreAuthorize",
            "Secured",
            "RolesAllowed",
            "Valid",
            "Validated",
            "NotNull"
    );

    private static final Pattern NULL_CHECK_PATTERN = Pattern.compile(
            "\\bObjects\\.requireNonNull\\s*\\(|\\bif\\s*\\([^)]*==\\s*null|\\bif\\s*\\([^)]*null\\s*==|\\bObjects\\.(isNull|nonNull)\\s*\\(");
    private static final Pattern EMPTY_CATCH_PATTERN = Pattern.compile(
            "catch\\s*\\([^)]*\\)\\s*\\{\\s*\\}");

    /**
     * Analyze a collection of file diff chunks for an AuditRecord.
     *
     * @param chunks      Parsed diff file chunks
     * @param auditRecord Associated audit record
     * @return AstAnalysisResult containing all class modifications and total risk count
     */
    public AstAnalysisResult analyzeDiffChunks(List<DiffFileChunk> chunks, AuditRecord auditRecord) {
        if (chunks == null || chunks.isEmpty()) {
            return AstAnalysisResult.builder()
                    .modifications(Collections.emptyList())
                    .totalFlaggedRisks(0)
                    .summary("No file changes detected in diff.")
                    .build();
        }

        List<ClassModificationRecord> modifications = new ArrayList<>();
        int totalFlaggedRisks = 0;

        for (DiffFileChunk chunk : chunks) {
            if (!chunk.isJavaFile()) {
                continue;
            }

            ClassModificationRecord record = analyzeJavaChunk(chunk, auditRecord);
            modifications.add(record);

            // Flagged risk calculation: dropped critical annotations + dropped null checks
            int droppedAnnotationRisks = record.getDroppedAnnotations().size();
            int droppedCheckRisks = record.getDroppedNullChecksCount();
            totalFlaggedRisks += (droppedAnnotationRisks + droppedCheckRisks);
        }

        String summary = String.format("Analyzed %d Java files. Flagged %d risk(s) across method signatures, dropped annotations, and defensive checks.",
                modifications.size(), totalFlaggedRisks);

        return AstAnalysisResult.builder()
                .modifications(modifications)
                .totalFlaggedRisks(totalFlaggedRisks)
                .summary(summary)
                .build();
    }

    /**
     * Analyze a single Java file diff chunk.
     */
    public ClassModificationRecord analyzeJavaChunk(DiffFileChunk chunk, AuditRecord auditRecord) {
        String filePath = chunk.filePath();
        String className = extractClassNameFromPath(filePath);
        String packageName = extractPackageNameFromPath(filePath);

        Optional<CompilationUnit> oldAstOpt = parseSafely(chunk.oldContentDelta());
        Optional<CompilationUnit> newAstOpt = parseSafely(chunk.newContentDelta());

        // Refine class and package names if AST is available
        if (newAstOpt.isPresent()) {
            CompilationUnit cu = newAstOpt.get();
            if (cu.getPackageDeclaration().isPresent()) {
                packageName = cu.getPackageDeclaration().get().getNameAsString();
            }
            Optional<ClassOrInterfaceDeclaration> classOpt = cu.findFirst(ClassOrInterfaceDeclaration.class);
            if (classOpt.isPresent() && !"SnippetWrapper".equals(classOpt.get().getNameAsString())) {
                className = classOpt.get().getNameAsString();
            }
        }

        List<String> droppedAnnotations = new ArrayList<>();
        List<String> modifiedMethods = new ArrayList<>();
        int droppedNullChecks = 0;

        if (oldAstOpt.isPresent() && newAstOpt.isPresent()) {
            CompilationUnit oldAst = oldAstOpt.get();
            CompilationUnit newAst = newAstOpt.get();

            droppedAnnotations.addAll(detectDroppedAnnotations(oldAst, newAst));
            modifiedMethods.addAll(extractAffectedPublicMethods(oldAst, newAst));
            droppedNullChecks = calculateDroppedDefensiveChecks(oldAst, newAst);
        } else {
            // Fallback for syntax errors or incomplete snippets
            log.info("Applying resilient fallback text-analysis for snippet in: {}", filePath);
            droppedAnnotations.addAll(fallbackDetectDroppedAnnotations(chunk.oldContentDelta(), chunk.newContentDelta()));
            modifiedMethods.addAll(fallbackExtractMethods(chunk.newContentDelta()));
            droppedNullChecks = fallbackCalculateDroppedChecks(chunk.oldContentDelta(), chunk.newContentDelta());
        }

        return ClassModificationRecord.builder()
                .auditRecord(auditRecord)
                .className(className)
                .packageName(packageName)
                .filePath(filePath)
                .changeType(chunk.changeType())
                .modifiedMethods(modifiedMethods)
                .droppedAnnotations(droppedAnnotations)
                .droppedNullChecksCount(droppedNullChecks)
                .build();
    }

    /**
     * Detect dropped annotations from classes and methods between old and new ASTs.
     */
    private List<String> detectDroppedAnnotations(CompilationUnit oldAst, CompilationUnit newAst) {
        Set<String> dropped = new HashSet<>();

        // Map method signatures to annotations in old and new ASTs
        Map<String, Set<String>> oldMethodAnnotations = extractMethodAnnotations(oldAst);
        Map<String, Set<String>> newMethodAnnotations = extractMethodAnnotations(newAst);

        for (Map.Entry<String, Set<String>> entry : oldMethodAnnotations.entrySet()) {
            String methodKey = entry.getKey();
            Set<String> oldAnnotations = entry.getValue();
            Set<String> newAnnotations = newMethodAnnotations.getOrDefault(methodKey, Collections.emptySet());

            for (String ann : oldAnnotations) {
                if (isMonitoredAnnotation(ann) && !newAnnotations.contains(ann)) {
                    dropped.add("@" + ann);
                }
            }
        }

        // Check class-level dropped annotations
        Set<String> oldClassAnnotations = extractClassAnnotations(oldAst);
        Set<String> newClassAnnotations = extractClassAnnotations(newAst);
        for (String ann : oldClassAnnotations) {
            if (isMonitoredAnnotation(ann) && !newClassAnnotations.contains(ann)) {
                dropped.add("@" + ann);
            }
        }

        return new ArrayList<>(dropped);
    }

    /**
     * Extract public method signatures affected in the new AST.
     */
    private List<String> extractAffectedPublicMethods(CompilationUnit oldAst, CompilationUnit newAst) {
        Set<String> affected = new HashSet<>();

        List<MethodDeclaration> newPublicMethods = newAst.findAll(MethodDeclaration.class).stream()
                .filter(MethodDeclaration::isPublic)
                .toList();

        for (MethodDeclaration method : newPublicMethods) {
            affected.add(formatMethodSignature(method));
        }

        // Also include methods removed in oldAst
        List<MethodDeclaration> oldPublicMethods = oldAst.findAll(MethodDeclaration.class).stream()
                .filter(MethodDeclaration::isPublic)
                .toList();

        for (MethodDeclaration method : oldPublicMethods) {
            affected.add(formatMethodSignature(method));
        }

        return new ArrayList<>(affected);
    }

    /**
     * Count removed defensive checks between old and new ASTs.
     */
    private int calculateDroppedDefensiveChecks(CompilationUnit oldAst, CompilationUnit newAst) {
        int oldChecks = countDefensiveChecks(oldAst);
        int newChecks = countDefensiveChecks(newAst);
        return Math.max(0, oldChecks - newChecks);
    }

    private int countDefensiveChecks(CompilationUnit cu) {
        int count = 0;

        // 1. Objects.requireNonNull() calls
        List<MethodCallExpr> methodCalls = cu.findAll(MethodCallExpr.class);
        for (MethodCallExpr call : methodCalls) {
            if ("requireNonNull".equals(call.getNameAsString())) {
                count++;
            }
        }

        // 2. if (... == null) or if (null == ...) statements
        List<IfStmt> ifStmts = cu.findAll(IfStmt.class);
        for (IfStmt ifStmt : ifStmts) {
            boolean hasNullCheck = ifStmt.getCondition().findAll(BinaryExpr.class).stream()
                    .anyMatch(b -> (b.getOperator() == BinaryExpr.Operator.EQUALS || b.getOperator() == BinaryExpr.Operator.NOT_EQUALS)
                            && (b.getLeft() instanceof NullLiteralExpr || b.getRight() instanceof NullLiteralExpr));
            if (hasNullCheck) {
                count++;
            }
        }

        // 3. Empty catch blocks (empty body)
        List<CatchClause> catchClauses = cu.findAll(CatchClause.class);
        for (CatchClause cc : catchClauses) {
            if (cc.getBody().getStatements().isEmpty()) {
                count++;
            }
        }

        return count;
    }

    private Map<String, Set<String>> extractMethodAnnotations(CompilationUnit cu) {
        Map<String, Set<String>> map = new HashMap<>();
        for (MethodDeclaration m : cu.findAll(MethodDeclaration.class)) {
            String key = formatMethodSignature(m);
            Set<String> annotations = m.getAnnotations().stream()
                    .map(this::normalizeAnnotationName)
                    .collect(Collectors.toSet());
            map.put(key, annotations);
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

    private final JavaParser javaParser = new JavaParser();

    /**
     * Safe AST parsing with synthetic wrappers for partial diff snippets.
     */
    public Optional<CompilationUnit> parseSafely(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }

        // 1. Try parsing complete compilation unit
        ParseResult<CompilationUnit> result = javaParser.parse(code);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        // 2. Try wrapping in class declaration (for class body declarations / methods)
        String wrappedClass = "public class SnippetWrapper {\n" + code + "\n}";
        result = javaParser.parse(wrappedClass);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        // 3. Try wrapping inside a class and method (for statement snippets)
        String wrappedMethod = "public class SnippetWrapper {\npublic void snippetMethod() {\n" + code + "\n}\n}";
        result = javaParser.parse(wrappedMethod);
        if (result.isSuccessful() && result.getResult().isPresent()) {
            return result.getResult();
        }

        log.debug("Safe AST parsing could not parse code snippet into AST; will apply resilient fallback analysis.");
        return Optional.empty();
    }

    // --- Fallback Text/Regex Helpers for Broken Diff Snippets ---

    private List<String> fallbackDetectDroppedAnnotations(String oldCode, String newCode) {
        if (oldCode == null || oldCode.isBlank()) {
            return Collections.emptyList();
        }
        Set<String> dropped = new HashSet<>();
        for (String ann : MONITORED_ANNOTATIONS) {
            Pattern pattern = Pattern.compile("@" + ann + "\\b");
            if (pattern.matcher(oldCode).find() && (newCode == null || !pattern.matcher(newCode).find())) {
                dropped.add("@" + ann);
            }
        }
        return new ArrayList<>(dropped);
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
}
