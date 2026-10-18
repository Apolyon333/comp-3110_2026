import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads a text file and converts every line into a SourceLine.
 */
public class FileLoader {

    public static ArrayList<SourceLine> loadFile(String path) throws IOException {
        
        // We read all the lines in the file
        List<String> rawLines = Files.readAllLines(Paths.get(path));

        ArrayList<SourceLine> lines = new ArrayList<SourceLine>();
        for (int i = 0; i < rawLines.size(); i++) {
            String original = rawLines.get(i);
            String normalized = Preprocessor.normalize(original);

            SourceLine line = new SourceLine(i + 1, original, normalized);
            lines.add(line);
        }

        return lines;
    }
}
