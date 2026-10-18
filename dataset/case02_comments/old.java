public class Greeter {
    private final String name;

    public Greeter(String name) {
        this.name = name;
    }

    public String greet() {
        return "Hello, " + name;
    }

    public String shout() {
        return greet().toUpperCase();
    }

    public int nameLength() {
        return name.length();
    }

    public boolean hasName() {
        return !name.isEmpty();
    }
}
