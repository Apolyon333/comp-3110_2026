public class Shape {
    private final double width;
    private final double height;

    public Shape(double width, double height) {
        this.width = width;
        this.height = height;
    }

    public double area() {
        return width * height;
    }

    public double perimeter() {
        return 2.0 * (width + height);
    }

    public String describe() {
        return String.format("Shape %.1fx%.1f", width, height);
    }
}
