import java.util.ArrayList;
import java.util.List;

/**
 * Handles Steps 3, 4, and 5 of the LHDiff algorithm.
 * Feel free to change whatever, but I'd do it this way
 */
public class LHDiffMatcher {

    public static List<String> matchComplexLines(List<SourceLine> leftList, List<SourceLine> rightList) {
        List<String> complexMappings = new ArrayList<>();

        // TODO: 
        // 1. Generate Candidate List (Simhash + Hamming distance)
        // 2. Resolve Conflicts (Levenshtein + Cosine Similarity)
        // 3. Detect Line Splits

        return complexMappings;
    }
}