package com.example.keys.server;

public class MainServer {
    public static void main(String[] args) throws Exception {
        KeyServerConfig cfg = KeyServerConfig.fromArgs(args);
        KeyServer srv = new KeyServer(cfg);
        srv.run();
    }
}