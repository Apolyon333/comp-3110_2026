import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Bonus: a backward line-tracking-based investigation of known bug fixes.
 * The output is a set of potential introducing commits, NOT proof of causation.
 */
public final class CommitAnalyzer {
    private static final int MAX_DEPTH = 200;
    private static final long MAX_PAIR_CELLS = 6_000_000;
    private static final Pattern FIX_WORD = Pattern.compile(
            "\\b(fix(?:es|ed|ing)?|bug|defect|regression|hotfix|patch)\\b",
            Pattern.CASE_INSENSITIVE);

    /** Advisory only; callers must select a known bug-fixing commit. */
    public static boolean isBugFix(String commitMessage) {
        return commitMessage != null && FIX_WORD.matcher(commitMessage).find();
    }

    record Candidate(String fixPath, int fixedOldLine, String fixKind,
                     String commit, String originPath, int originLine,
                     String reason, int tracedTransitions, String sourceText) {}
    record Unresolved(String path, int line, String reason) {}
    record Result(String fixCommit, String subject, boolean messageHint,
                  List<Candidate> candidates, List<Unresolved> unresolved,
                  List<String> notes, int changedOldLines, int additionsOnlyFiles) {
        Set<String> commits() {
            Set<String> commits = new TreeSet<>();
            for (Candidate candidate : candidates) commits.add(candidate.commit());
            return commits;
        }
    }

    private record Group(List<Integer> oldLines, List<Integer> newLines) {}
    private record PairKey(String parent, String current, String oldPath, String newPath) {}
    private record PairData(List<SourceLine> oldLines, List<SourceLine> newLines,
                            Map<Integer, Group> byOld, Map<Integer, Group> byNew) {}
    private record Origin(String hash, String path, int line, String reason, int depth) {}

    private final GitHistory git;
    // Keep only a small number of mapped file pairs to limit memory use. Reused
    // across nearby traces, so a fix with multiple changed lines does not repeat work.
    private final Map<PairKey, PairData> pairs = new LinkedHashMap<>(32, .75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<PairKey, PairData> entry) {
            return size() > 32;
        }
    };

    private CommitAnalyzer(Path repo) throws IOException { git = new GitHistory(repo); }

    public static Result analyze(Path repo, String fix) throws IOException {
        return analyze(repo, fix, MAX_DEPTH);
    }

    public static Result analyze(Path repo, String fix, int maxDepth) throws IOException {
        if (maxDepth < 1 || maxDepth > 5000) {
            throw new IllegalArgumentException("History depth must be between 1 and 5000");
        }
        return new CommitAnalyzer(repo).find(fix, maxDepth);
    }

    private Result find(String fixRef, int maxDepth) throws IOException {
        String fix = git.resolve(fixRef);
        String subject = git.subject(fix);
        String parent = git.firstParent(fix);
        if (parent == null) throw new IllegalArgumentException("The selected fix has no parent commit");
        // Fails clearly if the fixing commit's parent is missing in a shallow clone.
        git.resolve(parent);
        List<Candidate> candidates = new ArrayList<>();
        List<Unresolved> unresolved = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        int changed = 0, additionsOnly = 0;

        for (GitHistory.Change change : git.diff(parent, fix)) {
            if (change.oldPath() == null) {
                additionsOnly++;
                notes.add("Added file (no earlier lines to trace): " + change.newPath());
                continue;
            }
            if (change.status().equals("T")) {
                notes.add("Skipped file type change: " + change.oldPath());
                continue;
            }
            PairData pair;
            try {
                pair = map(parent, fix, change.oldPath(), change.newPath());
            } catch (IOException e) {
                notes.add("Skipped " + change.oldPath() + ": " + e.getMessage());
                continue;
            }
            int before = changed;
            for (SourceLine old : pair.oldLines()) {
                if (!traceable(old)) continue;
                int n = old.getLineNumber();
                Group group = pair.byOld().get(n);
                if (group != null && equivalent(pair, group)) continue;
                changed++;
                String kind = group == null || group.newLines().isEmpty() ? "deleted" : "modified";
                try {
                    Origin origin = trace(parent, change.oldPath(), n, maxDepth);
                    candidates.add(new Candidate(change.oldPath(), n, kind, origin.hash(),
                            origin.path(), origin.line(), origin.reason(), origin.depth(),
                            old.getOriginalText().strip()));
                } catch (IOException e) {
                    // Do not turn truncated/inaccessible history into a false origin.
                    unresolved.add(new Unresolved(change.oldPath(), n, e.getMessage()));
                }
            }
            if (changed == before && !pair.oldLines().isEmpty()) {
                notes.add("No changed non-comment old lines to trace in " + change.oldPath()
                        + " (possibly insertion-only or formatting-only).");
            }
        }
        return new Result(fix, subject, isBugFix(subject), List.copyOf(candidates),
                List.copyOf(unresolved), List.copyOf(notes), changed, additionsOnly);
    }

    private Origin trace(String current, String path, int line, int maxDepth) throws IOException {
        for (int depth = 0; depth <= maxDepth; depth++) {
            String parent = git.firstParent(current);
            if (parent == null) return new Origin(current, path, line, "root snapshot", depth);
            if (depth == maxDepth) throw new IOException("History depth limit reached");
            GitHistory.Change change = null;
            for (GitHistory.Change item : git.diff(parent, current)) {
                if (path.equals(item.newPath())) { change = item; break; }
            }
            if (change == null) {
                // File not changed: same physical line in the first parent.
                current = parent;
                continue;
            }
            if (change.oldPath() == null) {
                return new Origin(current, path, line, "line in newly added file", depth);
            }
            if (change.status().equals("T")) throw new IOException("Historical file type change");
            PairData pair = map(parent, current, change.oldPath(), path);
            Group group = pair.byNew().get(line);
            if (group == null) return new Origin(current, path, line, "line added", depth);
            if (group.oldLines().size() != 1 || group.newLines().size() != 1) {
                // A single unambiguous predecessor is required; grouped ancestry
                // could have multiple sources. Report it explicitly rather than guessing.
                return new Origin(current, path, line, "grouped mapping (ambiguous ancestry)", depth);
            }
            if (!equivalent(pair, group)) {
                return new Origin(current, path, line, "line text modified", depth);
            }
            line = group.oldLines().get(0);
            path = change.oldPath();
            current = parent;
        }
        throw new IOException("History depth limit reached");
    }

    private PairData map(String parent, String current, String oldPath, String newPath) throws IOException {
        PairKey key = new PairKey(parent, current, oldPath, newPath);
        PairData cached = pairs.get(key);
        if (cached != null) return cached;
        List<SourceLine> oldLines = git.read(parent, oldPath);
        List<SourceLine> newLines = git.read(current, newPath);
        if ((long) oldLines.size() * newLines.size() > MAX_PAIR_CELLS) {
            throw new GitHistory.UnsupportedFileException("line-pair comparison exceeds 6 million cells");
        }
        Map<Integer, Group> byOld = new HashMap<>();
        Map<Integer, Group> byNew = new HashMap<>();
        // The original five-step LHDiff pipeline is the sole source of
        // line correspondences, including deletion, movement and grouped mappings.
        for (String mapping : LineTracker.map(oldLines, newLines)) {
            String[] fields = mapping.split("-", 2);
            List<Integer> sources = numbers(fields[0]);
            List<Integer> targets = fields[1].equals("-1") ? List.of() : numbers(fields[1]);
            Group group = new Group(sources, targets);
            for (int old : sources) byOld.put(old, group);
            for (int target : targets) byNew.put(target, group);
        }
        PairData result = new PairData(oldLines, newLines, byOld, byNew);
        pairs.put(key, result);
        return result;
    }

    private static List<Integer> numbers(String text) {
        return Arrays.stream(text.split(",")).map(Integer::parseInt).toList();
    }

    private static boolean equivalent(PairData pair, Group group) {
        if (group.newLines().isEmpty()) return false;
        // Case-sensitive comparison: LHDiff normalizes case to find candidates,
        // but changing the case of an identifier can be a meaningful code edit.
        return join(pair.oldLines(), group.oldLines()).equals(join(pair.newLines(), group.newLines()));
    }

    private static String join(List<SourceLine> lines, List<Integer> numbers) {
        StringJoiner text = new StringJoiner(" ");
        for (int n : numbers) text.add(lines.get(n - 1).getOriginalText().strip());
        return text.toString();
    }

    private static boolean traceable(SourceLine line) {
        String text = line.getOriginalText().strip();
        return !text.isEmpty() && !text.startsWith("//") && !text.startsWith("/*")
                && !text.startsWith("*/") && !text.startsWith("* ");
    }

    static void print(Result result) {
        System.out.println("Bug-fixing commit: " + result.fixCommit());
        System.out.println("Subject: " + result.subject());
        System.out.println("Fix-keyword hint: " + result.messageHint() + " (advisory only)");
        System.out.println("Changed/deleted old lines considered: " + result.changedOldLines());
        for (Candidate c : result.candidates()) {
            System.out.printf("  %s:%d (%s) -> %s %s:%d [%s, %d transitions]%n    %s%n",
                    c.fixPath(), c.fixedOldLine(), c.fixKind(), c.commit(),
                    c.originPath(), c.originLine(), c.reason(), c.tracedTransitions(), c.sourceText());
        }
        for (Unresolved u : result.unresolved()) {
            System.out.printf("  UNRESOLVED %s:%d: %s%n", u.path(), u.line(), u.reason());
        }
        for (String note : result.notes()) System.out.println("  NOTE: " + note);
        System.out.println("Potential introducing commits (" + result.commits().size() + "):");
        for (String hash : result.commits()) System.out.println("  " + hash);
        System.out.println("Unresolved old lines: " + result.unresolved().size());
        System.out.println("These are heuristic suspects, not proven causes.");
    }
}
