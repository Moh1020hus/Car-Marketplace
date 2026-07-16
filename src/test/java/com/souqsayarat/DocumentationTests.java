package com.souqsayarat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentationTests {

    private static final List<Path> SOURCE_ROOTS = List.of(
            Path.of("src", "main", "java"),
            Path.of("src", "test", "java"));
    private static final Pattern FUNCTION_DECLARATION = Pattern.compile(
            "(?m)^[ \\t]*(?:(?:public|protected|private|static|final|synchronized|abstract|default|native|strictfp)[ \\t]+)*"
                    + "(?:<[^>\\r\\n]+>[ \\t]+)?(?:[\\w$.<>\\[\\],?]+[ \\t]+)?([A-Za-z_]\\w*)[ \\t]*\\(");
    private static final Pattern QUOTED_STRING = Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"");
    private static final Pattern LOWERCASE_CALL = Pattern.compile("^[a-z_]\\w*$");
    private static final Pattern ENUM_CONSTANT = Pattern.compile("^[A-Z][A-Z0-9_]*$");
    private static final Set<String> CONTROL_FLOW_KEYWORDS = Set.of(
            "if", "for", "while", "switch", "catch", "return", "throw", "new", "super", "this");

    /**
     * Verifies that every explicit production and test function has adjacent Javadoc.
     *
     * @throws IOException when a Java source file cannot be read
     */
    @Test
    void everyExplicitBackendFunctionHasJavadoc() throws IOException {
        List<String> undocumentedFunctions = new ArrayList<>();

        for (Path sourceRoot : SOURCE_ROOTS) {
            try (Stream<Path> sourceFiles = Files.walk(sourceRoot)) {
                for (Path sourceFile : sourceFiles.filter(path -> path.toString().endsWith(".java")).toList()) {
                    findUndocumentedFunctions(sourceFile, undocumentedFunctions);
                }
            }
        }

        assertThat(undocumentedFunctions)
                .as("Every explicit backend and test constructor or method must have adjacent Javadoc")
                .isEmpty();
    }

    /**
     * Adds undocumented function locations found in one Java source file to the supplied result list.
     *
     * @param sourceFile Java source file to scan
     * @param undocumentedFunctions accumulated violation descriptions
     * @throws IOException when the source file cannot be read
     */
    private void findUndocumentedFunctions(Path sourceFile, List<String> undocumentedFunctions) throws IOException {
        String source = Files.readString(sourceFile);
        Matcher matcher = FUNCTION_DECLARATION.matcher(source);

        while (matcher.find()) {
            String functionName = matcher.group(1);
            if (isFunctionDeclaration(source, matcher, functionName) && !hasAdjacentJavadoc(source, matcher.start())) {
                long lineNumber = source.substring(0, matcher.start()).lines().count() + 1;
                undocumentedFunctions.add(sourceFile + ":" + lineNumber + " " + functionName + "()");
            }
        }
    }

    /**
     * Distinguishes explicit Java declarations from records, control flow, constructor calls, and method calls.
     *
     * @param source complete Java source
     * @param matcher current declaration-pattern match
     * @param functionName matched function name
     * @return {@code true} when the match represents an explicit function declaration
     */
    private boolean isFunctionDeclaration(String source, Matcher matcher, String functionName) {
        int lineEnd = source.indexOf('\n', matcher.start());
        String declarationLine = source.substring(matcher.start(), lineEnd < 0 ? source.length() : lineEnd).trim();

        if (CONTROL_FLOW_KEYWORDS.contains(functionName)
                || ENUM_CONSTANT.matcher(functionName).matches()
                || declarationLine.startsWith("record ")
                || declarationLine.contains(" record ")
                || declarationLine.startsWith("return ")
                || declarationLine.startsWith("throw ")
                || declarationLine.startsWith("new ")) {
            return false;
        }

        int declarationStart = matcher.start(1);
        String precedingText = source.substring(matcher.start(), declarationStart).trim();
        return (!precedingText.isEmpty() && !precedingText.endsWith(","))
                || !LOWERCASE_CALL.matcher(functionName).matches();
    }

    /**
     * Checks whether the declaration is immediately preceded only by Javadoc and optional annotations.
     *
     * @param source complete Java source
     * @param functionStart declaration start offset
     * @return {@code true} when adjacent Javadoc documents the declaration
     */
    private boolean hasAdjacentJavadoc(String source, int functionStart) {
        int javadocEnd = source.lastIndexOf("*/", functionStart);
        if (javadocEnd < 0) {
            return false;
        }

        int javadocStart = source.lastIndexOf("/**", javadocEnd);
        if (javadocStart < 0) {
            return false;
        }

        String betweenDocumentationAndFunction = source.substring(javadocEnd + 2, functionStart);
        String withoutQuotedAnnotationValues = QUOTED_STRING.matcher(betweenDocumentationAndFunction).replaceAll("");
        return !withoutQuotedAnnotationValues.matches("(?s).*[;{}].*");
    }
}
