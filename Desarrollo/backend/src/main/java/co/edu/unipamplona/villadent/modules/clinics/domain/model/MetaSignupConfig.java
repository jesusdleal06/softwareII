package co.edu.unipamplona.villadent.modules.clinics.domain.model;

/**
 * Meta configuration for Embedded Signup. The app secret stays on the backend
 * and is never serialized to the browser; only appId, configId and graphVersion
 * are returned to the client.
 */
public record MetaSignupConfig(
        String appId,
        String appSecret,
        String configId,
        String graphVersion,
        String apiUrl
) {

    public boolean configured() {
        return appId != null && !appId.isBlank()
                && appSecret != null && !appSecret.isBlank()
                && configId != null && !configId.isBlank();
    }
}
