import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;

public class FileCounter {

    public int countLines(String path) throws IOException {
        int count = 0;
        BufferedReader br = new BufferedReader(new FileReader(path));
        while (br.readLine() != null) {
            count++;
        }
        br.close();
        return count;
    }

    public boolean isEmpty(String path) throws IOException {
        return countLines(path) == 0;
    }
}
