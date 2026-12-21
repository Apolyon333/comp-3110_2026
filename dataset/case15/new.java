public class Grader {

    public String letter(int score) {
        String grade;
        int band = score / 10;
        switch (band) {
            case 10:
            case 9:
                grade = "A";
                break;
            case 8:
                grade = "B";
                break;
            case 7:
                grade = "C";
                break;
            default:
                grade = "F";
        }
        return grade;
    }

    public boolean passed(int score) {
        return score >= 70;
    }
}
