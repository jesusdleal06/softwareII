package co.edu.unipamplona.villadent.modules.dentists.infrastructure.web;

import co.edu.unipamplona.villadent.shared.security.CurrentUser;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.GetOwnDentistProfileUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.ReplaceOwnDentistPhotoUseCase;
import co.edu.unipamplona.villadent.modules.dentists.domain.ports.drivers.UpdateOwnDentistProfileUseCase;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/dentists/me")
public class DentistProfileController {
    private final GetOwnDentistProfileUseCase getProfile;
    private final UpdateOwnDentistProfileUseCase updateProfile;
    private final ReplaceOwnDentistPhotoUseCase replacePhoto;
    private final DentistWebMapper mapper;
    private final CurrentUser currentUser;

    public DentistProfileController(GetOwnDentistProfileUseCase getProfile,
                                    UpdateOwnDentistProfileUseCase updateProfile,
                                    ReplaceOwnDentistPhotoUseCase replacePhoto, DentistWebMapper mapper,
                                    CurrentUser currentUser) {
        this.getProfile = getProfile;
        this.updateProfile = updateProfile;
        this.replacePhoto = replacePhoto;
        this.mapper = mapper;
        this.currentUser = currentUser;
    }

    @GetMapping("/profile")
    public DentistProfileResponse get() {
        return mapper.toProfileResponse(getProfile.get(currentUser.userId()));
    }

    @PutMapping("/profile")
    public DentistProfileResponse update(
                                          @RequestBody UpdateDentistProfileRequest request) {
        return mapper.toProfileResponse(updateProfile.update(currentUser.userId(), mapper.toCommand(request)));
    }

    @PutMapping(path = "/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DentistProfileResponse upload(
                                          @RequestPart("photo") MultipartFile photo) throws IOException {
        return mapper.toProfileResponse(replacePhoto.replace(currentUser.userId(), photo.getBytes()));
    }

}
