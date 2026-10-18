public class OrderService {
    private final java.util.List<String> orders = new java.util.ArrayList<>();

    public void addOrder(String id) {
        orders.add(id);
        System.out.println("added " + id);
    }

    public boolean removeOrder(String id) {
        int idx = orders.indexOf(id);
        if (idx >= 0) {
            orders.remove(idx);
            return true;
        }
        return false;
    }

    public String summary(String prefix, String suffix, int limit) {
        String result = prefix + orders.size() + suffix;
        return result;
    }

    public void clear() {
        orders.clear();
    }
}
