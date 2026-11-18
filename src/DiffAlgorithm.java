import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Step 2: Detecting Unchanged Lines:
 * We apply the Unix diff algorithm (Longest Common Subsequence) 
 * to separate matched lines from unmatched ones (Left and Right lists).
 */
public class DiffAlgorithm {

    // Helper class to return multiple values from our algorithm
    public static class DiffResult {
        public List<String> mappedLines = new ArrayList<>(); // Format: "oldLine-newLine"
        public List<SourceLine> leftList = new ArrayList<>();  // Unmatched old lines
        public List<SourceLine> rightList = new ArrayList<>(); // Unmatched new lines
    }

    public static DiffResult applyUnixDiff(List<SourceLine> oldLines, List<SourceLine> newLines) {
        DiffResult result = new DiffResult();
        
        int m = oldLines.size();
        int n = newLines.size();
        
        // DP table for Longest Common Subsequence
        int[][] dp = new int[m + 1][n + 1];

        // We fill the table
        for (int i = 1; i <= m; i++) {
            String oldText = oldLines.get(i - 1).getNormalizedText();
            for (int j = 1; j <= n; j++) {
                String newText = newLines.get(j - 1).getNormalizedText();
                
                if (oldText.equals(newText)) {
                    // Match found
                    dp[i][j] = dp[i - 1][j - 1] + 1;
                } else {
                    // Take the max from top or left
                    dp[i][j] = Math.max(dp[i - 1][j], dp[i][j - 1]);
                }
            }
        }

        // Now we do backtracking from the bottom-right corner to 
        // find the matches and leftovers
        int i = m;
        int j = n;

        while (i > 0 && j > 0) {
            SourceLine oldL = oldLines.get(i - 1);
            SourceLine newL = newLines.get(j - 1);

            if (oldL.getNormalizedText().equals(newL.getNormalizedText())) {
                // Exact match (Unchanged line)
                result.mappedLines.add(oldL.getLineNumber() + "-" + newL.getLineNumber());
                i--;
                j--;
            } else if (dp[i - 1][j] >= dp[i][j - 1]) {
                // Unmatched old line -> goes to Left List
                result.leftList.add(oldL);
                i--;
            } else {
                // Unmatched new line -> goes to Right List
                result.rightList.add(newL);
                j--;
            }
        }

        // Finally, we add any remaining elements if we reached the edge of the matrix
        while (i > 0) {
            result.leftList.add(oldLines.get(i - 1));
            i--;
        }
        while (j > 0) {
            result.rightList.add(newLines.get(j - 1));
            j--;
        }

        // Because we backtrack from the end, our lists are built backwards.
        // We reverse them to maintain the original file order.
        Collections.reverse(result.mappedLines);
        Collections.reverse(result.leftList);
        Collections.reverse(result.rightList);

        return result;
    }
}