import java.util.*;

/** Independent small tests, not taken from the evaluation dataset. */
public final class RegressionTests {
    private static int passed = 0;

    private static List<SourceLine> lines(String... content) {
        List<SourceLine> result = new ArrayList<>();
        for (int i = 0; i < content.length; i++) {
            result.add(new SourceLine(i + 1, content[i], Preprocessor.normalize(content[i])));
        }
        return result;
    }

    private static void check(String name, boolean condition) {
        if (!condition) throw new IllegalStateException("Regression failed: " + name);
        System.out.println("[PASS] " + name);
        passed++;
    }

    public static void run() {
        passed = 0;
        check("Normalization", Preprocessor.normalize("  INT\tValue = 1; ").equals("int value = 1;"));
        check("Edit distance", Math.abs(LHDiffMatcher.levenshtein("cat", "cut") - 2.0/3) < 1e-9);
        check("Empty files", LineTracker.map(lines(), lines()).isEmpty());
        check("Deletion", LineTracker.map(lines("remove this;"), lines()).equals(List.of("1--1")));
        check("Insertion", LineTracker.map(lines(), lines("new statement;")).isEmpty());
        check("Unchanged", LineTracker.map(lines("int x = 1;"), lines(" INT X = 1;")).equals(List.of("1-1")));
        check("Shifted line", LineTracker.map(lines("return value;"), lines("// note", "return value;")).contains("1-2"));
        check("Split", LineTracker.map(lines("calculate(first, second, third);"),
                lines("calculate(first,", "second,", "third);")).contains("1-1,2,3"));
        check("Merge", LineTracker.map(lines("calculate(first,", "second,", "third);"),
                lines("calculate(first, second, third);")).contains("1,2,3-1"));
        check("Renaming with no exact anchor", LineTracker.map(
                lines("int total = 1;"), lines("int totals = 1;")).contains("1-1"));
        check("Unrelated line is not forced into a match", LineTracker.map(
                lines("alpha"), lines("xyz")).equals(List.of("1--1")));
        var merge = TestRunner.evaluate(List.of("1-1", "2-1"), List.of("1,2-1"), 2, 1);
        check("Equivalent merge notation", merge.pass());
        var deletion = TestRunner.evaluate(List.of("1--1"), List.of(), 1, 1);
        check("Implicit deletion", deletion.pass());
        var extra = TestRunner.evaluate(List.of("1-1"), List.of("1-1,2"), 1, 2);
        check("Extra target detected", !extra.pass() && extra.coveragePass());
        var wrong = TestRunner.evaluate(List.of("1--1"), List.of("1-1"), 1, 1);
        check("Incorrect deletion detected", !wrong.pass());
        System.out.println("Regression checks passed: " + passed);
    }
}
