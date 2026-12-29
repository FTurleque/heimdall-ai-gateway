package io.heimdall.gateway;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Compares the scope of the mutation analysis, written in the {@code pom.xml}, with the sources: the tests it runs and the
 * classes it changes.
 */
class MutationScopeTest {

    private static final Path MAIN = Path.of("src/main/java");
    private static final Path TESTS = Path.of("src/test/java");
    private static final Pattern PLAIN_TEST = Pattern.compile("^\\s*@(?:Parameterized)?Test\\b", Pattern.MULTILINE);
    private static final Pattern QUARKUS_TEST = Pattern.compile("^@Quarkus(?:Main)?Test\\b", Pattern.MULTILINE);
    private static final Pattern PARAMETER = Pattern.compile("<param>([\\w.]+)(\\*?)</param>");
    /** Exclusion followed, on its line, by a comment that gives its reason. */
    private static final Pattern EXCLUSION = Pattern.compile("<param>([\\w.]+)\\*?</param>[ \\t]*<!--\\s*\\w[^\\r\\n]*-->");

    /** Checks of the build and of the package structure: they exercise no code that a mutant can change. */
    private static final Set<String> STRUCTURAL =
            Set.of("io.heimdall.gateway.ArchitectureTest", "io.heimdall.gateway.MutationScopeTest");

    /** A name this test cannot read would leave its checks without a word, while PIT follows it. */
    @Test
    void readsEveryNameOfTheProfile() throws IOException {
        for (String element : List.of("targetClasses", "excludedClasses", "targetTests")) {
            String rest = PARAMETER.matcher(withoutComments(block(element))).replaceAll("").replace("<" + element + ">", "");
            assertEquals("", rest.strip(), element + " holds something else than names of classes or packages, each with an optional star at its end");
        }
    }

    @Test
    void listsEveryPlainTest() throws IOException {
        Set<String> expected = sources(TESTS, source -> PLAIN_TEST.matcher(source).find() && !QUARKUS_TEST.matcher(source).find());
        expected.removeAll(STRUCTURAL);
        assertFalse(expected.isEmpty());
        assertEquals(expected, names(PARAMETER, withoutComments(block("targetTests"))));
    }

    @Test
    void changesOrExcludesEveryClass() throws IOException {
        String targets = withoutComments(block("targetClasses"));
        Set<String> excluded = names(PARAMETER, withoutComments(block("excludedClasses")));
        Set<String> unlisted = sources(MAIN, source -> true);
        assertFalse(unlisted.isEmpty());
        unlisted.removeIf(name -> excluded.contains(name) || targeted(name, targets));
        assertEquals(Set.of(), unlisted, "Classes absent from both lists of the mutation profile in pom.xml. For each one, either write a "
                + "test without @QuarkusTest, list it in <targetTests> and list the class in <targetClasses>, or list the class in "
                + "<excludedClasses> followed on the same line by a comment that gives the reason.");
    }

    @Test
    void listsNoClassThatDoesNotExistNorOneTwice() throws IOException {
        Set<String> classes = sources(MAIN, source -> true);
        Set<String> excluded = names(PARAMETER, withoutComments(block("excludedClasses")));
        Set<String> targeted = names(PARAMETER, withoutComments(block("targetClasses")));
        // A name that ends with a dot stands for a package.
        targeted.removeIf(name -> name.endsWith(".") && classes.stream().anyMatch(source -> source.startsWith(name)));
        assertEquals(Set.of(), targeted.stream().filter(excluded::contains).collect(Collectors.toSet()), "both changed and excluded");
        targeted.addAll(excluded);
        targeted.removeAll(classes);
        assertEquals(Set.of(), targeted, "names of the mutation profile without a source");
    }

    /** Without a star, PIT leaves the nested classes out and nothing tells it. The star of a package covers them. */
    @Test
    void changesTheNestedClassesOfEveryClassNamed() throws IOException {
        Set<String> alone = PARAMETER.matcher(withoutComments(block("targetClasses"))).results().filter(found -> found.group(2).isEmpty())
                .map(found -> found.group(1)).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(Set.of(), alone, "names of <targetClasses> without a star at their end");
    }

    /** The star of an exclusion is there for the nested classes, and PIT excludes a class even when it is listed to be changed. */
    @Test
    void excludesNoOtherClassThanTheOnesNamed() throws IOException {
        String block = withoutComments(block("excludedClasses"));
        Set<String> starred = PARAMETER.matcher(block).results().filter(found -> !found.group(2).isEmpty()).map(found -> found.group(1))
                .collect(Collectors.toSet());
        Set<String> silent = sources(MAIN, source -> true);
        silent.removeAll(names(PARAMETER, block));
        silent.removeIf(name -> starred.stream().noneMatch(name::startsWith));
        assertEquals(Set.of(), silent, "classes that the star of an exclusion takes out of the mutation although no exclusion names them");
    }

    @Test
    void givesAReasonForEveryExclusion() throws IOException {
        String block = block("excludedClasses");
        assertEquals(names(PARAMETER, withoutComments(block)), names(EXCLUSION, block), "an exclusion has its reason in a comment on its line");
    }

    /** Tells whether a class, or its whole package, is listed. A name that ends with a star covers the nested classes. */
    private static boolean targeted(String name, String targets) {
        Matcher parameters = PARAMETER.matcher(targets);
        while (parameters.find()) {
            String listed = parameters.group(1);
            if (listed.equals(name) || listed.endsWith(".") && !parameters.group(2).isEmpty() && name.startsWith(listed)) {
                return true;
            }
        }
        return false;
    }

    /** Names of the classes of a folder whose source is accepted, the descriptions of the packages left out. */
    private static Set<String> sources(Path folder, Predicate<String> accepted) throws IOException {
        Set<String> names = new TreeSet<>();
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String name = folder.relativize(file).toString().replace(".java", "").replaceAll("[/\\\\]", ".");
                if (!name.endsWith("package-info") && accepted.test(Files.readString(file))) {
                    names.add(name);
                }
            }
        }
        return names;
    }

    private static Set<String> names(Pattern pattern, String block) {
        return pattern.matcher(block).results().map(found -> found.group(1)).collect(Collectors.toCollection(TreeSet::new));
    }

    private static String block(String element) throws IOException {
        String pom = Files.readString(Path.of("pom.xml"));
        return pom.substring(pom.indexOf("<" + element + ">"), pom.indexOf("</" + element + ">"));
    }

    private static String withoutComments(String block) {
        return block.replaceAll("(?s)<!--.*?-->", "");
    }
}
