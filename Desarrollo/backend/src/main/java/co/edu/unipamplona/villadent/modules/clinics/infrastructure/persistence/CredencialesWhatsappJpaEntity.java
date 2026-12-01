package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "credenciales_whatsapp")
public class CredencialesWhatsappJpaEntity {

    @Id
    @Column(name = "id_clinica")
    private Long clinicId;

    @Column(name = "phone_number_id", nullable = false, unique = true, length = 40)
    private String phoneNumberId;

    @Column(name = "numero_negocio", nullable = false, length = 40)
    private String businessNumber;

    @Column(name = "token_cifrado", nullable = false)
    private byte[] encryptedToken;

    @Column(name = "plantilla_recordatorio", nullable = false, length = 120)
    private String reminderTemplate;

    @Column(name = "plantilla_verificacion", length = 120)
    private String verificationTemplate;

    @Column(name = "plantilla_confirmacion", length = 120)
    private String confirmationTemplate;

    @Column(name = "idioma_plantilla", nullable = false, length = 10)
    private String language;

    @Column(name = "activo", nullable = false)
    private boolean active;

    public Long getClinicId() {
        return clinicId;
    }

    public void setClinicId(Long clinicId) {
        this.clinicId = clinicId;
    }

    public String getPhoneNumberId() {
        return phoneNumberId;
    }

    public void setPhoneNumberId(String phoneNumberId) {
        this.phoneNumberId = phoneNumberId;
    }

    public String getBusinessNumber() {
        return businessNumber;
    }

    public void setBusinessNumber(String businessNumber) {
        this.businessNumber = businessNumber;
    }

    public byte[] getEncryptedToken() {
        return encryptedToken;
    }

    public void setEncryptedToken(byte[] encryptedToken) {
        this.encryptedToken = encryptedToken;
    }

    public String getReminderTemplate() {
        return reminderTemplate;
    }

    public void setReminderTemplate(String reminderTemplate) {
        this.reminderTemplate = reminderTemplate;
    }

    public String getVerificationTemplate() {
        return verificationTemplate;
    }

    public void setVerificationTemplate(String verificationTemplate) {
        this.verificationTemplate = verificationTemplate;
    }

    public String getConfirmationTemplate() {
        return confirmationTemplate;
    }

    public void setConfirmationTemplate(String confirmationTemplate) {
        this.confirmationTemplate = confirmationTemplate;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
