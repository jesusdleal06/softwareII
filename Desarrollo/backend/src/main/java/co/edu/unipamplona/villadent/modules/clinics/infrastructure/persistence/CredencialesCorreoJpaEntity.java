package co.edu.unipamplona.villadent.modules.clinics.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "credenciales_correo")
public class CredencialesCorreoJpaEntity {

    @Id
    @Column(name = "id_clinica")
    private Long clinicId;

    @Column(name = "host", nullable = false, length = 255)
    private String host;

    @Column(name = "puerto", nullable = false)
    private int port;

    @Column(name = "usuario", nullable = false, length = 255)
    private String user;

    @Column(name = "secreto_cifrado", nullable = false)
    private byte[] encryptedSecret;

    @Column(name = "remitente", nullable = false, length = 255)
    private String sender;

    @Column(name = "remitente_nombre", length = 120)
    private String senderName;

    @Column(name = "activo", nullable = false)
    private boolean active;

    public Long getClinicId() {
        return clinicId;
    }

    public void setClinicId(Long clinicId) {
        this.clinicId = clinicId;
    }

    public String getHost() {
        return host;
    }

    public void setHost(String host) {
        this.host = host;
    }

    public int getPort() {
        return port;
    }

    public void setPort(int port) {
        this.port = port;
    }

    public String getUser() {
        return user;
    }

    public void setUser(String user) {
        this.user = user;
    }

    public byte[] getEncryptedSecret() {
        return encryptedSecret;
    }

    public void setEncryptedSecret(byte[] encryptedSecret) {
        this.encryptedSecret = encryptedSecret;
    }

    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
