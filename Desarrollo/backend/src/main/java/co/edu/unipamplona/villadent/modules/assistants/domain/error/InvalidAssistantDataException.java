package co.edu.unipamplona.villadent.modules.assistants.domain.error;

import co.edu.unipamplona.villadent.shared.error.DomainException;

public class InvalidAssistantDataException extends DomainException {

    public InvalidAssistantDataException(String detail) {
        super("INVALID_ASSISTANT_DATA", detail, 400);
    }
}
