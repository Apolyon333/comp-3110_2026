import java.util.ArrayList;
import java.util.List;

public class TaskList {
    private final List<String> tasks = new ArrayList<>();
    private boolean debug = true;

    public void add(String task) {
        if (debug) {
            System.out.println("adding " + task);
        }
        tasks.add(task);
    }

    public void legacyImport(String csv) {
        for (String part : csv.split(",")) {
            tasks.add(part.trim());
        }
    }

    public String get(int i) {
        return tasks.get(i);
    }

    public int size() {
        return tasks.size();
    }
}
