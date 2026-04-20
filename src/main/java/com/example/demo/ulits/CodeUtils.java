package com.example.demo.ulits;

import com.example.demo.domain.SchemaTableMapping;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class CodeUtils {

    public static String generateMD5Hash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate MD5 hash", e);
        }
    }

    public static String generateMD5Hash(SchemaTableMapping schemaTableMapping) {
        return generateMD5Hash(schemaTableMapping.toString());
    }

}
