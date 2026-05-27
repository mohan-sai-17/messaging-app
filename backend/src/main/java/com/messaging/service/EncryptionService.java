package com.messaging.service;

import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import javax.crypto.spec.SecretKeySpec;
import java.security.*;
import java.security.spec.MGF1ParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Encryption Service using Bouncy Castle APIs.
 *
 * Implements a hybrid encryption scheme:
 *   - RSA-2048 with OAEP (SHA-256) for key exchange (via Bouncy Castle)
 *   - AES-256-GCM for symmetric message encryption (via Bouncy Castle)
 *
 * Flow:
 *   1. Server generates RSA-2048 key pairs for each user using Bouncy Castle.
 *   2. Public keys are stored on the server; private keys are returned to the client.
 *   3. Client encrypts messages using recipient's public key before transmission.
 *   4. Server stores only encrypted ciphertext — it cannot read message content.
 */
@Service
public class EncryptionService {

    private static final String RSA_ALGORITHM    = "RSA";
    private static final String AES_ALGORITHM    = "AES/GCM/NoPadding";
    private static final String BC_PROVIDER      = "BC";
    private static final int    RSA_KEY_SIZE     = 2048;
    private static final int    AES_KEY_SIZE     = 256;
    private static final int    GCM_IV_LENGTH    = 12;   // 96-bit IV (NIST recommended)
    private static final int    GCM_TAG_LENGTH   = 128;  // 128-bit authentication tag

    static {
        // Register Bouncy Castle as a JCA security provider
        if (Security.getProvider("BC") == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    /**
     * Generates an RSA-2048 key pair using Bouncy Castle.
     * Called during user registration.
     *
     * @return Map containing base64-encoded "publicKey" and "privateKey"
     */
    public Map<String, String> generateKeyPair() throws NoSuchAlgorithmException, NoSuchProviderException {
        KeyPairGenerator keyPairGen = KeyPairGenerator.getInstance(RSA_ALGORITHM, BC_PROVIDER);
        keyPairGen.initialize(RSA_KEY_SIZE, new SecureRandom());
        KeyPair keyPair = keyPairGen.generateKeyPair();

        // Public key: X.509/SPKI format (importable by browser SubtleCrypto)
        String publicKey  = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        // Private key: PKCS#8 format (importable by browser SubtleCrypto)
        String privateKey = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());

        Map<String, String> keys = new HashMap<>();
        keys.put("publicKey", publicKey);
        keys.put("privateKey", privateKey);
        return keys;
    }

    /**
     * Encrypts a plaintext message using hybrid encryption (server-side utility).
     *
     * Steps:
     *   1. Generate a random AES-256 key.
     *   2. Encrypt the message with AES-256-GCM.
     *   3. Encrypt the AES key with the recipient's RSA public key (RSA-OAEP SHA-256).
     *
     * @param message              Plaintext message
     * @param recipientPublicKeyB64 Recipient's RSA public key (base64, SPKI format)
     * @return Map with encryptedContent, encryptedKey, and iv (all base64)
     */
    public Map<String, String> encryptMessage(String message, String recipientPublicKeyB64) throws Exception {
        // 1. Generate AES-256 symmetric key
        KeyGenerator aesKeyGen = KeyGenerator.getInstance("AES", BC_PROVIDER);
        aesKeyGen.init(AES_KEY_SIZE, new SecureRandom());
        SecretKey aesKey = aesKeyGen.generateKey();

        // 2. Generate random 96-bit IV for AES-GCM
        byte[] iv = new byte[GCM_IV_LENGTH];
        new SecureRandom().nextBytes(iv);

        // 3. Encrypt message with AES-256-GCM using Bouncy Castle
        Cipher aesCipher = Cipher.getInstance(AES_ALGORITHM, BC_PROVIDER);
        aesCipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));
        byte[] encryptedMessage = aesCipher.doFinal(message.getBytes("UTF-8"));

        // 4. Encrypt AES key with recipient's RSA public key (OAEP SHA-256 via Bouncy Castle)
        PublicKey recipientPublicKey = deserializePublicKey(recipientPublicKeyB64);
        Cipher rsaCipher = Cipher.getInstance("RSA/ECB/OAEPPadding", BC_PROVIDER);
        OAEPParameterSpec oaepSpec = new OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
        rsaCipher.init(Cipher.ENCRYPT_MODE, recipientPublicKey, oaepSpec);
        byte[] encryptedAesKey = rsaCipher.doFinal(aesKey.getEncoded());

        Map<String, String> result = new HashMap<>();
        result.put("encryptedContent", Base64.getEncoder().encodeToString(encryptedMessage));
        result.put("encryptedKey",     Base64.getEncoder().encodeToString(encryptedAesKey));
        result.put("iv",               Base64.getEncoder().encodeToString(iv));
        return result;
    }

    /**
     * Decrypts a message using the recipient's RSA private key (server-side utility).
     *
     * Steps:
     *   1. Decrypt the AES key using RSA-OAEP (Bouncy Castle).
     *   2. Decrypt the message content using AES-256-GCM (Bouncy Castle).
     *
     * @param encryptedContent Base64-encoded AES-GCM ciphertext
     * @param encryptedKey     Base64-encoded RSA-encrypted AES key
     * @param iv               Base64-encoded AES-GCM IV
     * @param privateKeyB64    Base64-encoded RSA private key (PKCS#8)
     * @return Decrypted plaintext message
     */
    public String decryptMessage(String encryptedContent, String encryptedKey,
                                 String iv, String privateKeyB64) throws Exception {
        // 1. Decrypt AES key using RSA private key (Bouncy Castle OAEP)
        PrivateKey privateKey = deserializePrivateKey(privateKeyB64);
        Cipher rsaCipher = Cipher.getInstance("RSA/ECB/OAEPPadding", BC_PROVIDER);
        OAEPParameterSpec oaepSpec = new OAEPParameterSpec(
                "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);
        rsaCipher.init(Cipher.DECRYPT_MODE, privateKey, oaepSpec);
        byte[] aesKeyBytes = rsaCipher.doFinal(Base64.getDecoder().decode(encryptedKey));

        // 2. Reconstruct AES key and decrypt message content
        SecretKey aesKey = new SecretKeySpec(aesKeyBytes, "AES");
        Cipher aesCipher = Cipher.getInstance(AES_ALGORITHM, BC_PROVIDER);
        aesCipher.init(Cipher.DECRYPT_MODE, aesKey,
                new GCMParameterSpec(GCM_TAG_LENGTH, Base64.getDecoder().decode(iv)));
        byte[] decryptedBytes = aesCipher.doFinal(Base64.getDecoder().decode(encryptedContent));

        return new String(decryptedBytes, "UTF-8");
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private PublicKey deserializePublicKey(String base64Key) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(base64Key);
        KeyFactory keyFactory = KeyFactory.getInstance(RSA_ALGORITHM, BC_PROVIDER);
        return keyFactory.generatePublic(new X509EncodedKeySpec(keyBytes));
    }

    private PrivateKey deserializePrivateKey(String base64Key) throws Exception {
        byte[] keyBytes = Base64.getDecoder().decode(base64Key);
        KeyFactory keyFactory = KeyFactory.getInstance(RSA_ALGORITHM, BC_PROVIDER);
        return keyFactory.generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
    }
}
