public class Greeter {
    private final String name;

    public Greeter(String name) {
        this.name = name;
    }

    public String greet() {
        // polite greeting
        return "Hello, " + name + "!";
    }

    public String shout() {
        return greet().toUpperCase() + "!!";
    }

    public int nameLength() {
        // number of characters
        return name.length();
    }

    public boolean hasName() {
        return name != null && !name.isEmpty();
    }
}
