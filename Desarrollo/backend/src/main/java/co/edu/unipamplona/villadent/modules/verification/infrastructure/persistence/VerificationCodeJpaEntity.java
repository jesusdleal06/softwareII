package co.edu.unipamplona.villadent.modules.verification.infrastructure.persistence;

import org.hibernate.annotations.TenantId;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "codigos_verificacion")
public class VerificationCodeJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_codigo")
    private Long id;

    @Column(name = "telefono", nullable = false, length = 10)
    private String phone;

    @Column(name = "hash_codigo", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "hash_verificacion", nullable = false, length = 64)
    private String verificationIdHash;

    @Column(name = "expira_en", nullable = false)
    private Instant expiresAt;

    @Column(name = "intentos", nullable = false)
    private int attempts;

    @Column(name = "estado", nullable = false, length = 16)
    private String state;

    @Column(name = "invalidado", nullable = false)
    private boolean invalidated;

    @Column(name = "ip_cliente", length = 45)
    private String clientIp;

    @CreationTimestamp
    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public void setCodeHash(String codeHash) {
        this.codeHash = codeHash;
    }

    public String getVerificationIdHash() {
        return verificationIdHash;
    }

    public void setVerificationIdHash(String verificationIdHash) {
        this.verificationIdHash = verificationIdHash;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public boolean isInvalidated() {
        return invalidated;
    }

    public void setInvalidated(boolean invalidated) {
        this.invalidated = invalidated;
    }

    public String getClientIp() {
        return clientIp;
    }

    public void setClientIp(String clientIp) {
        this.clientIp = clientIp;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
    // Tenant discriminator managed by Hibernate (@TenantId). No accessors on purpose:
    // Hibernate sets it on persist and filters every query by the current tenant.
    @TenantId
    @Column(name = "id_clinica", nullable = false)
    private Long clinicId;

}
