public class Validator {

    public boolean checkName(String s) {
        if (s == null) {
            return false;
        }
        return s.length() > 2;
    }

    public boolean checkEmail(String s) {
        if (s == null) {
            return false;
        }
        return s.contains("@");
    }

    public boolean checkPhone(String s) {
        if (s == null) {
            return false;
        }
        return s.matches("\\d{10}");
    }
}
