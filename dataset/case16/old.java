import java.util.ArrayList;
import java.util.List;

public class NameFilter {

    public List<String> longNames(List<String> names, int min) {
        List<String> result = new ArrayList<>();
        for (String name : names) {
            if (name.length() >= min) {
                result.add(name.toUpperCase());
            }
        }
        return result;
    }

    public int totalLength(List<String> names) {
        int total = 0;
        for (String name : names) {
            total += name.length();
        }
        return total;
    }
}
