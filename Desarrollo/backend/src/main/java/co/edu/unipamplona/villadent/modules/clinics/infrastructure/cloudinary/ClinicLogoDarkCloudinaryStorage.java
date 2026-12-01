package co.edu.unipamplona.villadent.modules.clinics.infrastructure.cloudinary;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicLogoDarkStorage;
import co.edu.unipamplona.villadent.shared.cloudinary.CloudinaryClient;

/**
 * Stores the clinic dark-theme logo in its own file, next to the light logo, so it
 * shares the platform client without depending on the dentists module.
 */
public class ClinicLogoDarkCloudinaryStorage implements ClinicLogoDarkStorage {

    private static final String FOLDER = "villadent/clinics";
    private static final String FILE_NAME = "clinic-logo-dark";

    private final CloudinaryClient client;

    public ClinicLogoDarkCloudinaryStorage(CloudinaryClient client) {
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
