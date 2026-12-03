package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.MetaSignupConfig;

/** Driven port around the Meta Graph API used by Embedded Signup. */
public interface WhatsAppEmbeddedSignupClient {

    /** Exchanges the single-use Embedded Signup code for a business access token. */
    String exchangeCode(String code, MetaSignupConfig config);

    /** Registers the phone number with the six digit PIN. */
    void registerPhone(String accessToken, String phoneNumberId, String pin, MetaSignupConfig config);

    /** Subscribes the app to the WABA so inbound messages keep arriving. */
    void subscribeApp(String accessToken, String wabaId, MetaSignupConfig config);
}
