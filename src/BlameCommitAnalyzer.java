
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BlameCommitAnalyzer {

    // Identify potential bug-fixing commits.
   public static boolean isBugFix(String commitMessage) {
    if (commitMessage == null) {
        return false;
    }

    return Pattern.compile(
            "\\b(fix(?:es|ed|ing)?|hotfix(?:es)?|"
            + "repair(?:s|ed|ing)?|"
            + "correct(?:s|ed|ing)?|"
            + "resolve(?:s|d|ing)?)\\b",
            Pattern.CASE_INSENSITIVE
    ).matcher(commitMessage).find();
}

    // Execute a Git command inside the selected repository.
    private static List<String> runGit(
            String repoPath, String... args)
            throws IOException, InterruptedException {

        List<String> command = new ArrayList<>();
        command.add("git");

        for (String arg : args) {
            command.add(arg);
        }

        ProcessBuilder builder =
                new ProcessBuilder(command);

        builder.directory(new File(repoPath));
        builder.redirectErrorStream(true);

        Process process = builder.start();

        List<String> output = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(),
                        java.nio.charset.StandardCharsets.UTF_8))) {

            String line;

            while ((line = reader.readLine()) != null) {
                output.add(line);
            }
        }

        int exitCode = process.waitFor();

        if (exitCode != 0) {
            throw new IOException(
                    "Git command failed: " + output);
        }

        return output;
    }

    // Check whether a file is a supported source code file.
    private static boolean isSourceFile(String file) {

        return file.matches(
                "(?i).+\\.(java|py|c|cpp|h|hpp|cs|js|ts|go|rs|kt)$");
    }

    // Analyze one potential bug-fixing commit.
    public static void analyzeCommit(
            String repoPath, String commit)
            throws IOException, InterruptedException {

        commit = runGit(repoPath, "rev-parse",
                "--verify", commit + "^{commit}").get(0);

        String message = runGit(repoPath,
                "show", "-s", "--format=%s", commit).get(0);

        if (!isBugFix(message)) {
            return;
        }

        List<String> parents = runGit(repoPath,
                "rev-list", "--parents", "-n", "1", commit);

        String[] hashes = parents.get(0).split("\\s+");

        // Skip root and merge commits.
        if (hashes.length != 2) {
            return;
        }

        String parent = hashes[1];

        List<String> files = runGit(repoPath,
                "diff", "--no-renames", "--name-only",
                "--diff-filter=MD", parent, commit, "--");

        Set<String> reported = new LinkedHashSet<>();

        System.out.println("\n=================================");
        System.out.println("Potential Bug-Fixing Commit: "
                + commit);
        System.out.println("Message: " + message);

        for (String file : files) {

            if (!isSourceFile(file)) {
                continue;
            }

            List<String> diff = runGit(repoPath,
                    "diff", "--no-ext-diff",
                    "--no-renames", "--no-color",
                    "--unified=0",
                    parent, commit, "--", file);

            int oldLine = 0;
            boolean insideHunk = false;

            Pattern hunkPattern = Pattern.compile(
                    "^@@ -(\\d+)(?:,\\d+)? "
                    + "\\+\\d+(?:,\\d+)? @@.*");

            for (String line : diff) {

                Matcher matcher = hunkPattern.matcher(line);

                if (matcher.matches()) {

                    oldLine = Integer.parseInt(
                            matcher.group(1));

                    insideHunk = true;
                    continue;
                }

                if (!insideHunk) {
                    continue;
                }

                // Removed lines also represent the old
                // version of modified source code lines.
                if (line.startsWith("-")) {

                    String code = line.substring(1).trim();

                    if (!code.isEmpty()
                            && !code.startsWith("//")
                            && !code.startsWith("/*")
                            && !code.startsWith("*")
                            && !code.startsWith("#")) {

                        List<String> blame = runGit(repoPath,
                                "blame", "--line-porcelain",
                                "-L", oldLine + "," + oldLine,
                                parent, "--", file);

                        if (!blame.isEmpty()) {

                            String introducingCommit =
                                    blame.get(0).split("\\s+")[0];

                            String key = file + ":" + oldLine
                                    + ":" + introducingCommit;

                            if (reported.add(key)) {

                                String introducingMessage =
                                        runGit(repoPath,
                                                "show", "-s",
                                                "--format=%s",
                                                introducingCommit)
                                                .get(0);

                                System.out.println("\nFile: " + file);
                                System.out.println("Affected old line: "
                                        + oldLine);
                                System.out.println("Old code: " + code);
                                System.out.println(
                                        "Potential Bug-Introducing Commit: "
                                        + introducingCommit);
                                System.out.println(
                                        "Introducing Message: "
                                        + introducingMessage);
                            }
                        }
                    }

                    oldLine++;

                } else if (line.startsWith(" ")) {
                    oldLine++;
                }
            }
        }

        if (reported.isEmpty()) {
            System.out.println(
                    "No traceable modified/deleted source lines found.");
        }

        System.out.println("=================================");
    }

    // Analyze the repository's reachable commit history.
    public static void analyzeRepository(String repoPath)
            throws IOException, InterruptedException {

        List<String> commits = runGit(repoPath,
                "log", "--format=%H");

        for (String commit : commits) {
            analyzeCommit(repoPath, commit);
        }
    }
    // Automatically find potential fixes and trace them using LHDiff.
public static void analyzeRepositoryWithLHDiff(String repoPath)
        throws IOException, InterruptedException {

    List<String> commits = runGit(
            repoPath,
            "log",
            "--no-merges",
            "--min-parents=1",
            "--format=%H%x09%s"
    );

    int analyzed = 0;

    System.out.println("===== LHDIFF BUG COMMIT ANALYSIS =====");

    for (String entry : commits) {

        String[] fields = entry.split("\t", 2);

        if (fields.length != 2) {
            continue;
        }

        String commit = fields[0];
        String message = fields[1];

        if (!isBugFix(message)) {
            continue;
        }
        List<String> changedFiles = runGit(
        repoPath,
        "diff",
        "--name-only",
        "--no-renames",
        commit + "^",
        commit,
        "--"
);

if (changedFiles.stream().noneMatch(
        BlameCommitAnalyzer::isSourceFile)) {
    continue;
}
        System.out.println(
                "\n=================================");

        CommitAnalyzer.Result result =
                CommitAnalyzer.analyze(
                        java.nio.file.Path.of(repoPath),
                        commit);

        CommitAnalyzer.print(result);
        analyzed++;
    }

    System.out.println(
            "\nPotential bug-fixing commits analyzed: "
                    + analyzed);

    System.out.println(
            "Results are heuristic candidates, "
                    + "not proven causes.");
}
    public static void main(String[] args) {

        String repoPath = args.length > 0 ? args[0] : ".";

        try {

            System.out.println("===== BUG COMMIT ANALYSIS =====");

            if (args.length > 1) {
                analyzeCommit(repoPath, args[1]);
            } else {
                analyzeRepository(repoPath);
            }

            System.out.println("\nAnalysis complete.");

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Analysis interrupted.");

        } catch (IOException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
