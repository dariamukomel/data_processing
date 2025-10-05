package com.example.keys.server;

import java.nio.file.Path;

public record KeyServerConfig(
        int port,
        int workerThreads,
        String issuerDn,
        Path signingKeyPem,
        Path signingCertPem,
        int rsaBits
) {
    public static KeyServerConfig fromArgs(String[] args) {
        int port = 9090;
        int workers = Math.max(2, Runtime.getRuntime().availableProcessors());
        String issuer = "CN=Example Issuer, O=KeyGen";
        Path key = Path.of("issuer.key");
        Path cert = Path.of("issuer.crt");
        int bits = 8192;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--workers" -> workers = Integer.parseInt(args[++i]);
                case "--issuer" -> issuer = args[++i];
                case "--signing-key" -> key = Path.of(args[++i]);
                case "--signing-cert" -> cert = Path.of(args[++i]);
                case "--rsa-bits" -> bits = Integer.parseInt(args[++i]);
                default -> {
                }
            }
        }
        return new KeyServerConfig(port, workers, issuer, key, cert, bits);
    }
}