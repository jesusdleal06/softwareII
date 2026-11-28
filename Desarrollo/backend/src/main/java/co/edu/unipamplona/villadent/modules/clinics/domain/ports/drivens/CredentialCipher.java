package co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivens;

public interface CredentialCipher {

    byte[] encrypt(String plaintext);

    String decrypt(byte[] ciphertext);
}
