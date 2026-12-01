package co.edu.unipamplona.villadent.modules.clinics.infrastructure.cloudinary;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens.ClinicFaviconStorage;
import co.edu.unipamplona.villadent.shared.cloudinary.CloudinaryClient;

/**
 * Stores the clinic favicon next to the logo, in the same folder, so it shares the
 * platform client without depending on the dentists module.
 */
public class ClinicFaviconCloudinaryStorage implements ClinicFaviconStorage {

    private static final String FOLDER = "villadent/clinics";
    private static final String FILE_NAME = "clinic-favicon";

    private final CloudinaryClient client;

    public ClinicFaviconCloudinaryStorage(CloudinaryClient client) {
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
