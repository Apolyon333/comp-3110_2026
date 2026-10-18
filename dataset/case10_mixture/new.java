public class OrderService {
    private final java.util.List<String> pending = new java.util.ArrayList<>();

    public void addOrder(String id) {
        if (id == null || id.isEmpty()) {
            return;
        }
        pending.add(id);
    }

    public boolean removeOrder(String id) {
        int idx = pending.indexOf(id);
        if (idx >= 0) {
            pending.remove(idx);
            return true;
        }
        return false;
    }

    public String summary(String prefix,
            String suffix, int limit) {
        String result = prefix + pending.size() + suffix;
        return result;
    }

    public void clear() {
        pending.clear();
    }
}
