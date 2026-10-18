import java.io.IOException;
import java.util.ArrayList;

/**
 * Usage: java Main <old_file> <new_file>
 *
 * Loads both files and applies Step 1 (normalize)
 *
 * TODO apply step 2 (detect unchanged lines)
 */
public class Main {

    public static void main(String[] args) {
        if (args.length != 2) {
            System.out.println("Usage: java Main <old_file> <new_file>");
            return;
        }

        try {

            // Normalizing
            ArrayList<SourceLine> oldLines = FileLoader.loadFile(args[0]);
            ArrayList<SourceLine> newLines = FileLoader.loadFile(args[1]);

        } catch (IOException e) {
            System.out.println("Could not read the file: " + e.getMessage());
        }
    }
}
