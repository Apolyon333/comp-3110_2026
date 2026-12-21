public class Grader {

    public String letter(int score) {
        String grade;
        int band = score / 10;
        if (band == 10 || band == 9) {
            grade = "A";
        } else if (band == 8) {
            grade = "B";
        } else if (band == 7) {
            grade = "C";
        } else {
            grade = "F";
        }
        return grade;
    }

    public boolean passed(int score) {
        return score >= 70;
    }
}
