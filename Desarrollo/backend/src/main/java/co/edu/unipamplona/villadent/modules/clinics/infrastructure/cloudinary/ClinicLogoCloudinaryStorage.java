package co.edu.unipamplona.villadent.modules.clinics.infrastructure.cloudinary;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicLogoStorage;
import co.edu.unipamplona.villadent.shared.cloudinary.CloudinaryClient;

/**
 * Stores the clinic logo in its own folder, so it shares the platform client
 * without depending on the dentists module.
 */
public class ClinicLogoCloudinaryStorage implements ClinicLogoStorage {

    private static final String FOLDER = "villadent/clinics";
    private static final String FILE_NAME = "clinic-logo";

    private final CloudinaryClient client;

    public ClinicLogoCloudinaryStorage(CloudinaryClient client) {
        this.client = client;
    }

    @Override
    public String store(byte[] bytes, String contentType) {
        var asset = client.upload("image", null, FOLDER, FILE_NAME, contentType, bytes);
        if (asset.secureUrl() == null || asset.secureUrl().isBlank()) {
            throw new IllegalStateException("Cloudinary did not return an image URL");
        }
        return asset.secureUrl();
    }
}
