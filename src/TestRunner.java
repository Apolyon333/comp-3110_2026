import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class TestRunner {
    public static final String RESET = "\u001B[0m";
    public static final String RED   = "\u001B[31m";
    public static final String GREEN = "\u001B[32m";

    // Runs all test cases inside the given dataset directory
    public static void runAllTests(String datasetPath) {
        File root = new File(datasetPath);
        File[] testCases = root.listFiles(File::isDirectory);

        if (testCases == null || testCases.length == 0) {
            System.out.println("Nothing to work with in " + datasetPath);
            return;
        }

        int passedCount = 0;
        for (File testCase : testCases) {
            if (runSingleTest(testCase)) {
                passedCount++;
                System.out.println(GREEN + "[PASS] " + testCase.getName() + RESET);
            } else {
                System.out.println(RED + "[FAIL] " + testCase.getName() + RESET);
            }
        }
        
        // Calculate total accuracy
        double accuracy = ((double) passedCount / testCases.length) * 100;
        System.out.printf("\nTotal: %d/%d (%.2f%% Correct)\n", passedCount, testCases.length, accuracy);
    }

    // Runs a single test case given its directory path
    public static boolean runSingleTest(File testDir) {
        String oldPath = testDir.getAbsolutePath() + File.separator + "old.java";
        String newPath = testDir.getAbsolutePath() + File.separator + "new.java";
        String expectedPath = testDir.getAbsolutePath() + File.separator + "expected.txt";

        try {

            // Step 1: Load and normalize files 
            ArrayList<SourceLine> oldLines = FileLoader.loadFile(oldPath);
            ArrayList<SourceLine> newLines = FileLoader.loadFile(newPath);

            // Step 2: Apply Diff to detect unchanged lines
            DiffAlgorithm.DiffResult diffResult = DiffAlgorithm.applyUnixDiff(oldLines, newLines);

            // For now, our output is just the exactly matched lines.
            // Later, you'll need to append the results of Step 3, 4 and 5 here
            List<String> actualOutput = diffResult.mappedLines;

            // Load expected results
            List<String> expectedOutput = Files.readAllLines(Paths.get(expectedPath));
            
            return compareOutputs(expectedOutput, actualOutput);

        } catch (IOException e) {
            System.out.println("Error reading files in " + testDir.getName());
            return false;
        }
    }

    // Checks if all expected mappings are present in the actual output
    private static boolean compareOutputs(List<String> expected, List<String> actual) {
        for (String expectedLine : expected) {
            String cleanLine = expectedLine.trim();
            if (cleanLine.isEmpty()) {
                continue;
            }
            if (!actual.contains(cleanLine)) {
                return false;
            }
        }
        return true;
    }
}