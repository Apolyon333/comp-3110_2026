import java.io.IOException;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        try {
            if (args.length == 1 && args[0].equals("--bonus-test")) {
                if (!BonusTests.run()) System.exit(1);
            } else if ((args.length == 3 || args.length == 4) && args[0].equals("--bonus")) {
                int depth = args.length == 4 ? Integer.parseInt(args[3]) : 200;
                CommitAnalyzer.print(CommitAnalyzer.analyze(Path.of(args[1]), args[2], depth));
            } else if (args.length == 1 && args[0].equals("--self-test")) {
                RegressionTests.run();
            } else if (args.length == 1 && args[0].equals("--test")) {
                if (!TestRunner.runAllTests("dataset")) System.exit(1);
            } else if (args.length == 2 && args[0].equals("--test")) {
                if (!TestRunner.runSingleTest(Path.of(args[1]).toFile())) System.exit(1);
            } else if (args.length == 2) {
                var oldLines = FileLoader.loadFile(args[0]);
                var newLines = FileLoader.loadFile(args[1]);
                for (String mapping : LineTracker.map(oldLines, newLines)) {
                    System.out.println(mapping);
                }
            } else {
                System.err.println("Usage: java Main <old_file> <new_file>");
                System.err.println("       java Main --test [test_folder]");
                System.err.println("       java Main --self-test");
                System.err.println("       java Main --bonus <git_repo> <fix_commit> [max_depth]");
                System.err.println("       java Main --bonus-test");
                System.exit(2);
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(2);
        }
    }
}
