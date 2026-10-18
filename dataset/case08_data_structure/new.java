import java.util.HashSet;
import java.util.Set;

public class Registry {
    private final Set<String> items = new HashSet<>();

    public void register(String item) {
        items.add(item);
    }

    public int size() {
        return items.size();
    }

    public void printAll() {
        for (String item : items) {
            System.out.println(item);
        }
    }
}
