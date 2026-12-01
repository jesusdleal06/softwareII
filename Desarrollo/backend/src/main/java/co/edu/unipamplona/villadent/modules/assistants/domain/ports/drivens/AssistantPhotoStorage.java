package co.edu.unipamplona.villadent.modules.assistants.domain.ports.drivens;

public interface AssistantPhotoStorage {
    StoredImage upload(byte[] bytes, String contentType);

    record StoredImage(String url, String publicId) {}
}
