public class Report {
    private static final int LIMIT = 100;

    public String build(String title,
            String author, int pages,
            boolean draft) {
        StringBuilder sb = new StringBuilder();
        sb.append(title).append(" by ")
                .append(author).append(" (")
                .append(pages).append(" pages)");
        if (draft) {
            sb.append(" [DRAFT]");
        }
        return sb.toString();
    }

    public int countWords(String text) {
        return text.trim().isEmpty()
                ? 0
                : text.trim().split("\\s+").length;
    }

    public boolean isLong(int pages) {
        return pages > LIMIT;
    }
}
