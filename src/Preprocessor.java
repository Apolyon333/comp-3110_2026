/**
 * Step 1: Normalizing.
 *
 * Normalizes the text of a line. First we convert everything to low case letters,
 * then we replace every space and tab with " ".
 */
public class Preprocessor {

    public static String normalize(String text) {

        String result = text.toLowerCase(java.util.Locale.ROOT);

        // We are not only replacing blanks, but also tabs, jumplines...
        result = result.replaceAll("\\s+", " ").trim();

        return result;
    }
}
