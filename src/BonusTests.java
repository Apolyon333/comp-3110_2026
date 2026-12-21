import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Reproducible, local-only Git histories with independently specified ground truth. */
final class BonusTests {
    private static final String CORRECT = """
            class Calculator {
                int adjust(int amount) {
                    int result = amount + 1;
                    return result;
                }
                int unchanged(int value) {
                    return value * 2;
                }
            }
            """;
    private static final String BUGGY = CORRECT.replace("amount + 1", "amount - 1");

    private record Scenario(String name, CommitAnalyzer.Result result, Set<String> truth,
                            boolean operationalCheck) {}

    private static final class Fixture implements AutoCloseable {
        final Path dir;
        final GitHistory git;
        Fixture() throws IOException, InterruptedException {
            dir = Files.createTempDirectory("lhdiff-bonus-");
            Process init = new ProcessBuilder("git", "init", "-q", dir.toString())
                    .redirectErrorStream(true).start();
            String output = new String(init.getInputStream().readAllBytes());
            if (init.waitFor() != 0) throw new IOException("git init failed: " + output);
            git = new GitHistory(dir);
            git.run("config", "user.name", "Bonus Test");
            git.run("config", "user.email", "bonus@example.invalid");
            git.run("config", "commit.gpgsign", "false");
            git.run("config", "core.autocrlf", "false");
            git.run("config", "core.hooksPath", dir.resolve("empty-hooks").toString());
        }
        void write(String path, String content) throws IOException {
            Path file = dir.resolve(path);
            Files.createDirectories(file.getParent());
            Files.writeString(file, content);
        }
        String commit(String subject) throws IOException {
            git.run("add", "-A");
            git.run("commit", "-q", "-m", subject);
            return git.resolve("HEAD");
        }
        CommitAnalyzer.Result analyze(String fix) throws IOException {
            return CommitAnalyzer.analyze(dir, fix);
        }
        @Override public void close() throws IOException {
            try (var walk = Files.walk(dir)) {
                for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) {
    if (System.getProperty("os.name").startsWith("Windows")
            && Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
        Files.setAttribute(p, "dos:readonly", false,
                LinkOption.NOFOLLOW_LINKS);
    }
    Files.delete(p);
}
            }
        }
    }

    private static Scenario shifted() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Implement correct calculation");
            f.write("Calculator.java", BUGGY);
            String origin = f.commit("Change arithmetic operator");
            String shifted = "// calculator module\n" + BUGGY;
            f.write("Calculator.java", shifted);
            f.commit("Add header comment");
            f.write("notes.txt", "Unrelated documentation\n");
            f.commit("Document module");
            f.write("Calculator.java", shifted.replace("amount - 1", "amount + 1"));
            String fix = f.commit("Fix off-by-two error");
            var result = f.analyze(fix);
            boolean evidence = result.candidates().stream().anyMatch(c -> c.commit().equals(origin)
                    && c.fixedOldLine() == 4 && c.originLine() == 3 && c.tracedTransitions() == 2);
            return new Scenario("Modified line, shifted by header", result, Set.of(origin),
                    evidence && result.commits().equals(Set.of(origin)));
        }
    }

    private static Scenario deletion() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Implement calculator");
            String buggy = CORRECT.replace("        return result;", "        result = 0;\n        return result;");
            f.write("Calculator.java", buggy);
            String origin = f.commit("Reset result");
            f.write("Calculator.java", CORRECT);
            var result = f.analyze(f.commit("Fix reset by removing statement"));
            boolean evidence = result.candidates().stream().anyMatch(c -> c.commit().equals(origin)
                    && c.fixKind().equals("deleted") && c.reason().equals("line added"));
            return new Scenario("Deleted buggy statement", result, Set.of(origin),
                    evidence && result.commits().equals(Set.of(origin)));
        }
    }

    private static Scenario renamed() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Initial correct implementation");
            f.write("Calculator.java", BUGGY);
            String origin = f.commit("Switch arithmetic operator");
            Files.move(f.dir.resolve("Calculator.java"), f.dir.resolve("New Calculator.java"));
            f.commit("Rename file");
            f.write("New Calculator.java", CORRECT);
            var result = f.analyze(f.commit("Fix arithmetic"));
            boolean evidence = result.candidates().stream().anyMatch(c -> c.commit().equals(origin)
                    && c.fixPath().equals("New Calculator.java")
                    && c.originPath().equals("Calculator.java"));
            return new Scenario("File rename between bug and fix", result, Set.of(origin),
                    evidence && result.commits().equals(Set.of(origin)));
        }
    }

    private static Scenario moved() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Initial correct implementation");
            f.write("Calculator.java", BUGGY);
            String origin = f.commit("Change arithmetic operator");
            String reordered = """
                    class Calculator {
                        int unchanged(int value) {
                            return value * 2;
                        }
                        int adjust(int amount) {
                            int result = amount - 1;
                            return result;
                        }
                    }
                    """;
            f.write("Calculator.java", reordered);
            f.commit("Move method below helper");
            f.write("Calculator.java", reordered.replace("amount - 1", "amount + 1"));
            var result = f.analyze(f.commit("Fix arithmetic"));
            boolean evidence = result.candidates().stream().anyMatch(c -> c.commit().equals(origin)
                    && c.fixedOldLine() == 6 && c.originLine() == 3);
            return new Scenario("Moved method between bug and fix", result, Set.of(origin),
                    evidence && result.commits().equals(Set.of(origin)));
        }
    }

    private static Scenario collateral() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            String unrelated = f.commit("Implement correct calculator and helper");
            f.write("Calculator.java", BUGGY);
            String origin = f.commit("Introduce wrong arithmetic");
            f.write("Calculator.java", CORRECT.replace("value * 2", "2 * value"));
            var result = f.analyze(f.commit("Fix arithmetic and reorder helper multiplication"));
            // The helper rewrite is not a bug fix; the correct provenance of that
            // incidental edit is a false positive with respect to the known bug.
            return new Scenario("Fix with unrelated refactor (limitation)", result, Set.of(origin),
                    result.commits().containsAll(Set.of(origin, unrelated)));
        }
    }

    private static Scenario insertionOnly() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Length.java", """
                    class Length {
                        int length(String value) {
                            return value.length();
                        }
                    }
                    """);
            String origin = f.commit("Implement length without null check");
            f.write("Length.java", """
                    class Length {
                        int length(String value) {
                            if (value == null) return 0;
                            return value.length();
                        }
                    }
                    """);
            var result = f.analyze(f.commit("Fix null input with guard"));
            return new Scenario("Insertion-only fix (limitation)", result, Set.of(origin),
                    result.changedOldLines() == 0 && result.commits().isEmpty());
        }
    }

    private static Scenario formatting() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Initial correct implementation");
            f.write("Calculator.java", "// header\n" + CORRECT.replace("    int adjust", "        int adjust"));
            var result = f.analyze(f.commit("Reformat and document code"));
            return new Scenario("Formatting/comment-only negative control", result, Set.of(),
                    result.changedOldLines() == 0 && result.commits().isEmpty());
        }
    }

    private static Scenario splitFormatting() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Example.java", "class Example {\n    void f() {\n        calculate(first, second, third);\n    }\n}\n");
            f.commit("Initial implementation");
            f.write("Example.java", "class Example {\n    void f() {\n        calculate(first,\n            second,\n            third);\n    }\n}\n");
            var result = f.analyze(f.commit("Wrap long call"));
            return new Scenario("Split formatting negative control", result, Set.of(),
                    result.changedOldLines() == 0 && result.commits().isEmpty());
        }
    }

    private static boolean depthCheck() throws Exception {
        try (Fixture f = new Fixture()) {
            f.write("Calculator.java", CORRECT);
            f.commit("Initial implementation");
            f.write("Calculator.java", BUGGY);
            f.commit("Introduce bug");
            f.write("notes.txt", "one\n");
            f.commit("Unrelated change one");
            f.write("notes.txt", "two\n");
            f.commit("Unrelated change two");
            f.write("Calculator.java", CORRECT);
            var result = CommitAnalyzer.analyze(f.dir, f.commit("Fix arithmetic"), 1);
            return result.commits().isEmpty() && result.unresolved().size() == 1
                    && result.unresolved().get(0).reason().contains("depth limit");
        }
    }

    static boolean run() throws IOException {
        try {
            List<Scenario> scenarios = List.of(shifted(), deletion(), renamed(), moved(),
                    collateral(), insertionOnly(), formatting(), splitFormatting());
            int tp = 0, fp = 0, fn = 0, exact = 0, operational = 0;
            System.out.println("BONUS: controlled bug-introduction evaluation");
            for (Scenario s : scenarios) {
                Set<String> actual = s.result().commits();
                Set<String> truePos = new HashSet<>(actual);
                truePos.retainAll(s.truth());
                int t = truePos.size(), p = actual.size() - t, n = s.truth().size() - t;
                tp += t; fp += p; fn += n;
                if (actual.equals(s.truth())) exact++;
                if (s.operationalCheck()) operational++;
                System.out.printf("[%s] %s | TP=%d FP=%d FN=%d | exact=%s%n",
                        s.operationalCheck() ? "PASS" : "FAIL", s.name(), t, p, n,
                        actual.equals(s.truth()));
                System.out.println("  Ground truth: " + new TreeSet<>(s.truth()));
                System.out.println("  Predicted:    " + actual);
                for (var candidate : s.result().candidates()) {
                    System.out.printf("  Evidence: %s:%d -> %s:%d [%s]%n", candidate.fixPath(),
                            candidate.fixedOldLine(), candidate.originPath(), candidate.originLine(),
                            candidate.reason());
                }
                for (var note : s.result().notes()) System.out.println("  Note: " + note);
            }
            double precision = tp + fp == 0 ? 0 : (double) tp / (tp + fp);
            double recall = tp + fn == 0 ? 0 : (double) tp / (tp + fn);
            double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
            boolean depth = depthCheck();
            boolean hint = CommitAnalyzer.isBugFix("Fix arithmetic")
                    && !CommitAnalyzer.isBugFix("Prefix parser");
            System.out.printf("[%s] Depth limit reports unresolved history%n", depth ? "PASS" : "FAIL");
            System.out.printf("[%s] Commit-message hint (advisory)%n", hint ? "PASS" : "FAIL");
            System.out.printf(Locale.ROOT,
                    "Operational checks: %d/%d%nExact candidate sets: %d/%d%nTP=%d FP=%d FN=%d%nPrecision=%.2f%% Recall=%.2f%% F1=%.2f%%%n",
                    operational + (depth ? 1 : 0) + (hint ? 1 : 0), scenarios.size() + 2,
                    exact, scenarios.size(), tp, fp, fn, 100*precision, 100*recall, 100*f1);
            System.out.println("Operational checks include documented limitation behavior; they are not accuracy scores.");
            System.out.println("Controlled fixtures only; results do not establish real-world accuracy.");
            return operational == scenarios.size() && depth && hint;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Bonus tests interrupted", e);
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("Bonus test failed", e);
        }
    }
}