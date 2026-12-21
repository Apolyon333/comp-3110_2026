import java.util.List;
import java.util.stream.Collectors;

public class NameFilter {

    public List<String> longNames(List<String> names, int min) {
        return names.stream()
                .filter(name -> name.length() >= min)
                .map(String::toUpperCase)
                .collect(Collectors.toList());
    }

    public int totalLength(List<String> names) {
        return names.stream().mapToInt(String::length).sum();
    }
}
