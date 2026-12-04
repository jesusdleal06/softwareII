package co.edu.unipamplona.villadent.shared.email;

/**
 * An image a message carries inside itself and its HTML body references as
 * {@code cid:<contentId>}. It travels with the mail, so the reader's client shows it
 * without fetching a remote file.
 */
public record InlineImage(String contentId, String fileName, String mimeType, byte[] content) {

    public InlineImage {
        if (contentId == null || contentId.isBlank()) {
            throw new IllegalArgumentException("The content id of an inline image is required.");
        }
        if (content == null || content.length == 0) {
            throw new IllegalArgumentException("The content of an inline image is required.");
        }
    }

    /** A PNG travelling as {@code cid:<contentId>}. */
    public static InlineImage png(String contentId, byte[] content) {
        return new InlineImage(contentId, contentId + ".png", "image/png", content);
    }
}
