package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Compares the tests that mutation analysis runs with the plain JUnit tests of the sources. */
class MutationScopeTest {

    private static final Path TESTS = Path.of("src/test/java");
    private static final Pattern PLAIN_TEST = Pattern.compile("^\\s*@(?:Parameterized)?Test\\b", Pattern.MULTILINE);
    private static final Pattern QUARKUS_TEST = Pattern.compile("^@Quarkus(?:Main)?Test\\b", Pattern.MULTILINE);

    /** Checks of the build and of the package structure: they exercise no code that a mutant can change. */
    private static final Set<String> STRUCTURAL =
            Set.of("io.heimdall.gateway.ArchitectureTest", "io.heimdall.gateway.MutationScopeTest");

    @Test
    void listsEveryPlainTest() throws IOException {
        Set<String> expected = new TreeSet<>();
        try (Stream<Path> files = Files.walk(TESTS)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = TESTS.relativize(file).toString().replace(".java", "").replaceAll("[/\\\\]", ".");
                String source = Files.readString(file);
                if (PLAIN_TEST.matcher(source).find() && !QUARKUS_TEST.matcher(source).find() && !STRUCTURAL.contains(name)) {
                    expected.add(name);
                }
            }
        }
        assertFalse(expected.isEmpty());
        assertEquals(expected, listed());
    }

    private static Set<String> listed() throws IOException {
        String pom = Files.readString(Path.of("pom.xml")).replaceAll("(?s)<!--.*?-->", "");
        String block = pom.substring(pom.indexOf("<targetTests>"), pom.indexOf("</targetTests>"));
        Matcher names = Pattern.compile("<param>([\\w.]+)</param>").matcher(block);
        Set<String> found = new TreeSet<>();
        while (names.find()) {
            found.add(names.group(1));
        }
        return found;
    }
}
