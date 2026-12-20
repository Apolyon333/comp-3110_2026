import java.util.*;

/** Shared pipeline for command-line use and evaluation. */
public final class LineTracker {
    private LineTracker() {}

    public static List<String> map(List<SourceLine> oldLines, List<SourceLine> newLines) {
        DiffAlgorithm.DiffResult diff = DiffAlgorithm.applyUnixDiff(oldLines, newLines);
        List<String> output = new ArrayList<>(diff.mappedLines);
        output.addAll(LHDiffMatcher.matchComplexLines(
                diff.leftList, diff.rightList, oldLines, newLines, diff.mappedLines));

        // Explicit deletion markers: an old nonblank line with no mapping.
        Set<Integer> mapped = new HashSet<>();
        Set<Integer> mappedNew = new HashSet<>();
        for (String row : output) {
            String[] parts = row.split("-", 2);
            for (String source : parts[0].split(",")) {
                int number = Integer.parseInt(source);
                if (number < 1 || number > oldLines.size() || !mapped.add(number)) {
                    throw new IllegalStateException("Old line mapped twice: " + source);
                }
            }
            for (String target : parts[1].split(",")) {
                int number = Integer.parseInt(target);
                if (number < 1 || number > newLines.size() || !mappedNew.add(number)) {
                    throw new IllegalStateException("Invalid or duplicated target: " + target);
                }
            }
        }
        for (SourceLine line : oldLines) {
            if (!line.isBlank() && !mapped.contains(line.getLineNumber())) {
                output.add(line.getLineNumber() + "--1");
            }
        }
        output.sort(Comparator.comparingInt(row -> Integer.parseInt(row.split("[-,]")[0])));
        return output;
    }
}
