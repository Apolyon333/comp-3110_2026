/**
 * The rationale behind this is to save not only the original line
 * of a file and its line number, but also the normalized version of the line.
 * 
 * If the orignialText is nos used in any instance, we may erase the originalText variable.
 */
public class SourceLine {

    private int lineNumber;
    private String originalText;
    private String normalizedText;

    public SourceLine(int lineNumber, String originalText, String normalizedText) {
        
        this.lineNumber = lineNumber;
        this.originalText = originalText;
        this.normalizedText = normalizedText;
    }

    public int getLineNumber() {
        return lineNumber;
    }

    public String getOriginalText() {
        return originalText;
    }

    public String getNormalizedText() {
        return normalizedText;
    }

    // I do not know if this will be useful, but programming it was fast, just in case.
    public boolean isBlank() {
        return normalizedText.equals("");
    }
}
