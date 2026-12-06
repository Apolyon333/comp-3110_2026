import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.io.File;

/**
 * Usage:
 * 
 * 1. java Main <old_file> <new_file>       (Normal exec)
 * 
 * 2. java Main --test                      (To run all tests in the database)
 * 
 * 3. java Main --test <test_folder_path>   (To run a specific test case)
 *
 * Loads both files and applies Step 1 (normalize)
 *
 * TODO apply step 2 (detect unchanged lines)
 */
public class Main {
    public static final String RESET = "\u001B[0m";
    public static final String RED   = "\u001B[31m";
    public static final String GREEN = "\u001B[32m";

    public static void main(String[] args) {
        // Goal 3: Bug commit analysis
if (args.length >= 1 && args[0].equals("--analyze")) {

    String repoPath = args.length >= 2
            ? args[1] : ".";

    try {
        CommitAnalyzer.analyzeRepository(repoPath);

    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        System.out.println("Analysis interrupted.");

    } catch (java.io.IOException e) {
        System.out.println(e.getMessage());
    }

    return;
}
        if (args.length == 1 && args[0].equals("--test")) {
            TestRunner.runAllTests("dataset");
            return;
        }

        if (args.length == 2 && args[0].equals("--test")){
            File testDir = new File(args[1]);
            if (!testDir.exists() || !testDir.isDirectory()) {
                System.out.println("Invalid test directory path.");
                return;
            }
            
            boolean passed = TestRunner.runSingleTest(testDir);
            if (passed){
                System.out.println(args[1] + GREEN + "[PASS]" + RESET);
                return;
            } else {
                System.out.println(args[1] + RED + "[FAIL]" + RESET);
                return;
            }
        }

        if (args.length != 2) {
            System.out.println("Usage: java Main <old_file> <new_file>");
            return;
        }

        try {

            // Normalizing
            ArrayList<SourceLine> oldLines = FileLoader.loadFile(args[0]);
            ArrayList<SourceLine> newLines = FileLoader.loadFile(args[1]);

            // Step 2
            DiffAlgorithm.DiffResult diffResult = DiffAlgorithm.applyUnixDiff(oldLines, newLines);

            // For now, our output is just the exactly matched lines.
            List<String> actualOutput = new ArrayList<>(diffResult.mappedLines);

            // TODO: Map the remaining lines (Steps 3, 4 and 5)
            // 1. Take diffResult.leftList and diffResult.rightList.
            // 2. Generate Candidate List (Simhash + Hamming distance).
            // 3. Resolve Conflicts (Levenshtein + Cosine Similarity).
            // 4. Detect Line Splits.
            // 5. Append the resulting mappings in "X-Y" format to 'actualOutput'.

            // Print the final mappings
            for (String mapping : actualOutput) {
                System.out.println(mapping);
            }

        } catch (IOException e) {
            System.out.println("Could not read the file: " + e.getMessage());
        }
    }
}
