public class Temperature
{
    private double celsius;

    public Temperature(double celsius)
    {
        this.celsius = celsius;
    }

    public double toFahrenheit()
    {
        return celsius * 9 / 5 + 32;
    }

    public boolean isFreezing()
    {
        if (celsius <= 0)
        {
            return true;
        }
        else
        {
            return false;
        }
    }
}
