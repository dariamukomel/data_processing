package com.example.keys.server;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.asn1.x509.BasicConstraints;
import org.bouncycastle.asn1.x509.Extension;
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.DefaultDigestAlgorithmIdentifierFinder;
import org.bouncycastle.operator.DefaultSignatureAlgorithmIdentifierFinder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;


import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;


public class CertificateGenerator {
    private final PrivateKey issuerKey;
    private final String issuerDn;
    private final int rsaBits;


    public record Generated(String privateKeyPem, String certPem) {
    }


    public CertificateGenerator(PrivateKey issuerKey, String issuerDn, int rsaBits) {
        this.issuerKey = issuerKey;
        this.issuerDn = issuerDn;
        this.rsaBits = rsaBits;
    }


    public Generated generateForSubject(String subjectCn) throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(rsaBits, SecureRandom.getInstanceStrong());
        KeyPair kp = kpg.generateKeyPair();


        X500Name issuer = new X500Name(issuerDn);
        X500Name subject = new X500Name("CN=" + subjectCn);


        Instant now = Instant.now();
        Date notBefore = Date.from(now.minus(1, ChronoUnit.MINUTES));
        Date notAfter = Date.from(now.plus(3650, ChronoUnit.DAYS)); // ~10 лет
        BigInteger serial = new BigInteger(160, new SecureRandom());


        SubjectPublicKeyInfo spki = SubjectPublicKeyInfo.getInstance(kp.getPublic().getEncoded());
        X509v3CertificateBuilder builder = new X509v3CertificateBuilder(
                issuer, serial, notBefore, notAfter, subject, spki
        );
        builder.addExtension(Extension.basicConstraints, true, new BasicConstraints(false));


        ContentSigner signer = new JcaContentSignerBuilder("SHA512withRSA")
                .setProvider("BC").build(issuerKey);


        X509CertificateHolder holder = builder.build(signer);


        String keyPem = PemUtils.toPem(kp.getPrivate());
        String crtPem = PemUtils.toPem(holder);
        return new Generated(keyPem, crtPem);
    }
}