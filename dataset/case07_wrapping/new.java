import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

public class FileCounter {

    public int countLines(String path) {
        int count = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(path))) {
            while (br.readLine() != null) {
                count++;
            }
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return -1;
        }
        return count;
    }

    public boolean isEmpty(String path) {
        return countLines(path) == 0;
    }
}
