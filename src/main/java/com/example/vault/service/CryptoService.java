package com.example.vault.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class CryptoService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128; // bits
    private static final int IV_SIZE = 12;         // bytes

    private final SecretKey secretKey;

    public CryptoService(@Value("${vault.crypto.master-key}") String base64Key) {
        byte[] decodedKey = Base64.getDecoder().decode(base64Key);
        this.secretKey = new SecretKeySpec(decodedKey, "AES");
    }

    /**
     * Encrypt input stream -> output stream.
     * Returns generated IV (to store in DB).
     */
    public byte[] encryptStream(InputStream input, OutputStream output) throws Exception {
        byte[] iv = new byte[IV_SIZE];
        new SecureRandom().nextBytes(iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

        try (CipherOutputStream cos = new CipherOutputStream(output, cipher)) {
            input.transferTo(cos);
        }
        return iv;
    }

    /**
     * Decrypt input stream -> output stream using IV from DB.
     */
    public void decryptStream(InputStream input, OutputStream output, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_LENGTH, iv));

        try (CipherInputStream cis = new CipherInputStream(input, cipher)) {
            cis.transferTo(output);
        }
    }

    // Helpers for storing IV
    public static String toBase64(byte[] data) {
        return Base64.getEncoder().encodeToString(data);
    }

    public static byte[] fromBase64(String base64) {
        return Base64.getDecoder().decode(base64);
    }

    public String getAlgorithmName() {   // ✅ for metadata storage
        return ALGORITHM;
    }
}
