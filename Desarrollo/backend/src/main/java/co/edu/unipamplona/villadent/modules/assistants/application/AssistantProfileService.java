package co.edu.unipamplona.villadent.modules.assistants.application;

import co.edu.unipamplona.villadent.modules.assistants.domain.error.AssistantPhotoUploadException;
import co.edu.unipamplona.villadent.modules.assistants.domain.error.InvalidAssistantDataException;
import co.edu.unipamplona.villadent.modules.assistants.domain.model.Assistant;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.AssistantResult;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.GetOwnAssistantProfileUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.ReplaceOwnAssistantPhotoUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.UpdateOwnAssistantProfileUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantPhotoStorage;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens.AssistantRepository;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.FindUserUseCase;
import co.edu.unipamplona.villadent.shared.error.DentistPhotoTooLargeException;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import org.springframework.transaction.annotation.Transactional;

/**
 * The assistant edits her own profile. The 5 MiB limit and the JPG/PNG/WebP signature
 * check are the same as the dentist profile: the browser is not trusted to declare a
 * content type, the bytes are.
 */
public class AssistantProfileService implements GetOwnAssistantProfileUseCase, UpdateOwnAssistantProfileUseCase,
        ReplaceOwnAssistantPhotoUseCase {
    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;

    private final AssistantRepository assistants;
    private final AssistantPhotoStorage photos;
    private final FindUserUseCase findUser;

    public AssistantProfileService(AssistantRepository assistants, AssistantPhotoStorage photos,
                                   FindUserUseCase findUser) {
        this.assistants = assistants;
        this.photos = photos;
        this.findUser = findUser;
    }

    /**
     * Not read-only: an account created outside the staff panel (bootstrap, clinic
     * provisioning, demo data) has no profile row yet, and reading her own profile is the
     * natural moment to create it from the name of the account. The write is idempotent.
     */
    @Override
    @Transactional
    public AssistantResult get(Long userId) {
        return RegisterAssistantService.toResult(ownAssistant(userId));
    }

    @Override
    @Transactional
    public AssistantResult update(Long userId, ProfileUpdate update) {
        Assistant assistant = ownAssistant(userId).updateProfile(
                update.firstName(), update.secondName(), update.firstSurname(), update.secondSurname(),
                update.position(), update.description());
        return RegisterAssistantService.toResult(assistants.save(assistant));
    }

    @Override
    @Transactional
    public AssistantResult replace(Long userId, byte[] photo) {
        Assistant assistant = ownAssistant(userId);
        if (photo.length > MAX_PHOTO_BYTES) {
            throw new DentistPhotoTooLargeException();
        }
        String contentType = detectContentType(photo);
        AssistantPhotoStorage.StoredImage image;
        try {
            image = photos.upload(photo, contentType);
        } catch (RuntimeException exception) {
            throw new AssistantPhotoUploadException(exception);
        }
        return RegisterAssistantService.toResult(assistants.save(assistant.replacePhoto(image.url(), image.publicId())));
    }

    /**
     * The profile of the signed-in assistant, created from her account name when no row
     * exists yet, so every creation path (staff panel, bootstrap, provisioning, demo
     * data) ends with a usable profile instead of a 404.
     */
    private Assistant ownAssistant(Long userId) {
        return assistants.findByUserId(userId).orElseGet(() -> assistants.save(Assistant.create(
                findUser.findById(userId)
                        .orElseThrow(() -> new NotFoundException("No se encontró la auxiliar."))
                        .name(),
                userId)));
    }

    private static String detectContentType(byte[] photo) {
        if (matches(photo, 0, 0xff, 0xd8, 0xff)) {
            return "image/jpeg";
        }
        if (matches(photo, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (matches(photo, 0, 'R', 'I', 'F', 'F') && matches(photo, 8, 'W', 'E', 'B', 'P')) {
            return "image/webp";
        }
        throw new InvalidAssistantDataException("La imagen debe ser JPG, PNG o WebP.");
    }

    private static boolean matches(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        for (int index = 0; index < expected.length; index++) {
            if (Byte.toUnsignedInt(bytes[offset + index]) != expected[index]) {
                return false;
            }
        }
        return true;
    }
}
