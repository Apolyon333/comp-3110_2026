import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

/** Evaluates the unchanged reference files, including deletions and grouped mappings. */
public final class TestRunner {
    private TestRunner() {}

    // Normalize grouped mappings into a set of target lines for each old line.
    // Keep deletion -1 separate from a real target. Missing old lines are deletions.
    static Map<Integer, Set<Integer>> parse(List<String> rows, int oldSize, int newSize) {
        Map<Integer, Set<Integer>> map = new TreeMap<>();
        for (String row : rows) {
            if (row.isBlank()) continue;
            String[] parts = row.trim().split("-", 2);
            if (parts.length != 2) throw new IllegalArgumentException("Invalid mapping: " + row);
            for (String source : parts[0].split(",")) {
                int a = Integer.parseInt(source.trim());
                if (a < 1 || a > oldSize) throw new IllegalArgumentException("Old line out of range: " + row);
                Set<Integer> targets = map.computeIfAbsent(a, key -> new TreeSet<>());
                for (String target : parts[1].split(",")) {
                    int b = Integer.parseInt(target.trim());
                    if (b != -1 && (b < 1 || b > newSize)) {
                        throw new IllegalArgumentException("New line out of range: " + row);
                    }
                    targets.add(b);
                }
                if (targets.contains(-1) && targets.size() > 1) {
                    throw new IllegalArgumentException("Conflicting deletion and mapping: " + row);
                }
            }
        }
        return map;
    }

    record Evaluation(int annotated, int covered, int exact, int expectedLinks,
                      int predictedLinks, int correctLinks, List<String> differences) {
        boolean pass() { return annotated > 0 && exact == annotated; }
        boolean coveragePass() { return annotated > 0 && covered == annotated; }
    }

    static Evaluation evaluate(List<String> expectedRows, List<String> actualRows,
            int oldSize, int newSize) {
        var expected = parse(expectedRows, oldSize, newSize);
        var actual = parse(actualRows, oldSize, newSize);
        int covered = 0, exact = 0, expectedLinks = 0, predictedLinks = 0, correctLinks = 0;
        List<String> differences = new ArrayList<>();
        for (var row : expected.entrySet()) {
            int oldLine = row.getKey();
            Set<Integer> wanted = row.getValue();
            Set<Integer> got = actual.getOrDefault(oldLine, Set.of(-1));
            if (got.containsAll(wanted)) covered++;
            if (got.equals(wanted)) exact++;
            else differences.add("  old " + oldLine + ": expected " + wanted + "; got " + got);
            // Count only annotated old lines: the Reiss reference lists are sparse.
            expectedLinks += wanted.size();
            predictedLinks += got.size();
            for (int link : wanted) if (got.contains(link)) correctLinks++;
        }
        return new Evaluation(expected.size(), covered, exact, expectedLinks,
                predictedLinks, correctLinks, differences);
    }

    private static Evaluation run(File testDir) throws IOException {
        var path = testDir.toPath();
        var oldLines = FileLoader.loadFile(path.resolve("old.java").toString());
        var newLines = FileLoader.loadFile(path.resolve("new.java").toString());
        return evaluate(Files.readAllLines(path.resolve("expected.txt")),
                LineTracker.map(oldLines, newLines), oldLines.size(), newLines.size());
    }

    private static void printCase(File dir, Evaluation result) {
        System.out.printf("[%s] %s  (exact %d/%d, coverage %d/%d)%n",
                result.pass() ? "PASS" : "FAIL", dir.getName(), result.exact(),
                result.annotated(), result.covered(), result.annotated());
        for (String difference : result.differences()) System.out.println(difference);
    }

    public static boolean runSingleTest(File testDir) {
        try {
            Evaluation result = run(testDir);
            printCase(testDir, result);
            return result.pass();
        } catch (IOException | RuntimeException e) {
            System.out.println("[ERROR] " + testDir + ": " + e.getMessage());
            return false;
        }
    }

    private static double percent(int a, int b) {
        return b == 0 ? 0 : 100.0 * a / b;
    }

    public static boolean runAllTests(String datasetPath) {
        File[] cases = new File(datasetPath).listFiles(File::isDirectory);
        if (cases == null || cases.length == 0) {
            System.err.println("No test cases in " + datasetPath);
            return false;
        }
        Arrays.sort(cases, Comparator.comparing(File::getName));
        int passed = 0, coveragePassed = 0, errors = 0, annotated = 0, exact = 0, covered = 0;
        int expectedLinks = 0, predictedLinks = 0, correctLinks = 0;
        for (File dir : cases) {
            try {
                Evaluation result = run(dir);
                printCase(dir, result);
                if (result.pass()) passed++;
                if (result.coveragePass()) coveragePassed++;
                annotated += result.annotated();
                exact += result.exact();
                covered += result.covered();
                expectedLinks += result.expectedLinks();
                predictedLinks += result.predictedLinks();
                correctLinks += result.correctLinks();
            } catch (IOException | RuntimeException e) {
                errors++;
                System.out.println("[ERROR] " + dir.getName() + ": " + e.getMessage());
            }
        }
        double precision = percent(correctLinks, predictedLinks);
        double recall = percent(correctLinks, expectedLinks);
        double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
        System.out.printf(Locale.ROOT, "%nStrict test cases: %d/%d (%.2f%%)%n",
                passed, cases.length, percent(passed, cases.length));
        System.out.printf(Locale.ROOT, "Coverage test cases: %d/%d (%.2f%%)%n",
                coveragePassed, cases.length, percent(coveragePassed, cases.length));
        System.out.printf(Locale.ROOT, "Annotated old lines exactly mapped: %d/%d (%.2f%%)%n",
                exact, annotated, percent(exact, annotated));
        System.out.printf(Locale.ROOT, "Annotated old lines with all expected targets: %d/%d (%.2f%%)%n",
                covered, annotated, percent(covered, annotated));
        System.out.printf(Locale.ROOT, "Annotated-link precision: %.2f%%; recall: %.2f%%; F1: %.2f%%%n",
                precision, recall, f1);
        System.out.printf("Execution errors: %d%n", errors);
        return passed == cases.length && errors == 0;
    }
}
