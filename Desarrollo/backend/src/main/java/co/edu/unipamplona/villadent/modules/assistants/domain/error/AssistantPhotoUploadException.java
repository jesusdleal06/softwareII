package co.edu.unipamplona.villadent.modules.assistants.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class AssistantPhotoUploadException extends DomainException {
    public AssistantPhotoUploadException(Throwable cause) {
        super("ASSISTANT_PHOTO_UPLOAD_FAILED", "No pudimos subir la imagen. Intenta de nuevo.", 502, cause);
    }
}
