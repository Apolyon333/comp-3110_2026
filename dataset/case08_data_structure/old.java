import java.util.ArrayList;
import java.util.List;

public class Registry {
    private final List<String> items = new ArrayList<>();

    public void register(String item) {
        if (!items.contains(item)) {
            items.add(item);
        }
    }

    public int size() {
        return items.size();
    }

    public void printAll() {
        for (int i = 0; i < items.size(); i++) {
            System.out.println(items.get(i));
        }
    }
}
