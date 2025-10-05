package com.example.keys.server;

import org.bouncycastle.asn1.pkcs.PrivateKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.openssl.PEMKeyPair;
import org.bouncycastle.openssl.PEMParser;
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter;


import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;


public class PemUtils {
    public static PrivateKey readPrivateKey(Path pemFile) throws Exception {
        String pem = Files.readString(pemFile, StandardCharsets.UTF_8);
        try (PEMParser parser = new PEMParser(new StringReader(pem))) {
            Object obj = parser.readObject();
            JcaPEMKeyConverter conv = new JcaPEMKeyConverter().setProvider("BC");
            if (obj instanceof PEMKeyPair kpair) {
                PrivateKeyInfo pki = kpair.getPrivateKeyInfo();
                return conv.getPrivateKey(pki);
            } else if (obj instanceof PrivateKeyInfo pki) {
                return conv.getPrivateKey(pki);
            } else {
                String clean = pem.replace("-----BEGIN PRIVATE KEY-----", "")
                        .replace("-----END PRIVATE KEY-----", "")
                        .replaceAll("\r?\n", "");
                byte[] der = java.util.Base64.getDecoder().decode(clean);
                return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
            }
        }
    }


    public static X509Certificate readCertificate(Path pemFile) throws Exception {
        try (Reader r = Files.newBufferedReader(pemFile, StandardCharsets.UTF_8)) {
            String all = Files.readString(pemFile, StandardCharsets.UTF_8);
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            return (X509Certificate) cf.generateCertificate(new java.io.ByteArrayInputStream(all.getBytes(StandardCharsets.UTF_8)));
        }
    }


    public static String toPem(X509CertificateHolder holder) throws IOException {
        String base64 = java.util.Base64.getEncoder().encodeToString(holder.getEncoded());
        return "-----BEGIN CERTIFICATE-----\n" + wrap64(base64) + "-----END CERTIFICATE-----\n";
    }


    public static String toPem(PrivateKey key) throws Exception {
        byte[] der = key.getEncoded();
        String base64 = java.util.Base64.getEncoder().encodeToString(der);
        return "-----BEGIN PRIVATE KEY-----\n" + wrap64(base64) + "-----END PRIVATE KEY-----\n";
    }


    private static String wrap64(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i += 64) sb.append(s, i, Math.min(i + 64, s.length())).append('\n');
        return sb.toString();
    }
}
