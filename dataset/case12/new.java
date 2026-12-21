import java.util.ArrayList;
import java.util.List;

public class TaskList {
    private final List<String> tasks = new ArrayList<>();

    public void add(String task) {
        tasks.add(task);
    }

    public String get(int i) {
        return tasks.get(i);
    }

    public int size() {
        return tasks.size();
    }
}
