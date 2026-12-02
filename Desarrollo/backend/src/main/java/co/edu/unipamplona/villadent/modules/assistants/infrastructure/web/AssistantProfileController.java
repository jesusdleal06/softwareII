package co.edu.unipamplona.villadent.modules.assistants.infrastructure.web;

import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.GetOwnAssistantProfileUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.ReplaceOwnAssistantPhotoUseCase;
import co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivers.UpdateOwnAssistantProfileUseCase;
import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** The assistant edits her own profile. Only her role reaches these paths (SecurityConfig). */
@RestController
@RequestMapping("/api/v1/assistants/me")
public class AssistantProfileController {
    private final GetOwnAssistantProfileUseCase getProfile;
    private final UpdateOwnAssistantProfileUseCase updateProfile;
    private final ReplaceOwnAssistantPhotoUseCase replacePhoto;
    private final AssistantWebMapper mapper;
    private final CurrentUser currentUser;

    public AssistantProfileController(GetOwnAssistantProfileUseCase getProfile,
                                      UpdateOwnAssistantProfileUseCase updateProfile,
                                      ReplaceOwnAssistantPhotoUseCase replacePhoto, AssistantWebMapper mapper,
                                      CurrentUser currentUser) {
        this.getProfile = getProfile;
        this.updateProfile = updateProfile;
        this.replacePhoto = replacePhoto;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @GetMapping("/profile")
    public AssistantProfileResponse get() {
        return mapper.toProfileResponse(getProfile.get(currentUser.userId()));
    }

    @PutMapping("/profile")
    public AssistantProfileResponse update(@RequestBody UpdateAssistantProfileRequest request) {
        return mapper.toProfileResponse(updateProfile.update(currentUser.userId(), mapper.toCommand(request)));
    }

    @PutMapping(path = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public AssistantProfileResponse upload(@RequestPart("photo") MultipartFile photo) throws IOException {
        return mapper.toProfileResponse(replacePhoto.replace(currentUser.userId(), photo.getBytes()));
    }
}
