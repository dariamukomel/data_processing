package com.example.keys.client;

import java.io.FileOutputStream;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;


public class MainClient {
    public static void main(String[] args) throws Exception {
        if (args.length < 3) {
            System.out.println("Usage: client <host> <port> <name> [--delay-sec N] [--exit-after-send]");
            return;
        }
        String host = args[0];
        int port = Integer.parseInt(args[1]);
        String name = args[2];
        int delay = 0;
        boolean exitAfterSend = false;
        for (int i = 3; i < args.length; i++) {
            switch (args[i]) {
                case "--delay-sec" -> delay = Integer.parseInt(args[++i]);
                case "--exit-after-send" -> exitAfterSend = true;
            }
        }


        try (SocketChannel ch = SocketChannel.open()) {
            ch.connect(new InetSocketAddress(host, port));
            byte[] nameBytes = name.getBytes(StandardCharsets.US_ASCII);
            ByteBuffer out = ByteBuffer.allocate(nameBytes.length + 1);
            out.put(nameBytes).put((byte) 0).flip();
            while (out.hasRemaining()) ch.write(out);


            if (exitAfterSend) {
                System.out.println("Simulating crash: exiting after send");
                return;
            }
            if (delay > 0) {
                System.out.println("Delaying " + delay + "s before reading...");
                Thread.sleep(Duration.ofSeconds(delay));
            }


            ByteBuffer lenBuf = ByteBuffer.allocate(4);
            readFully(ch, lenBuf);
            lenBuf.flip();
            int keyLen = lenBuf.getInt();
            ByteBuffer keyBuf = ByteBuffer.allocate(keyLen);
            readFully(ch, keyBuf);
            keyBuf.flip();


            lenBuf.clear();
            readFully(ch, lenBuf);
            lenBuf.flip();
            int crtLen = lenBuf.getInt();
            ByteBuffer crtBuf = ByteBuffer.allocate(crtLen);
            readFully(ch, crtBuf);
            crtBuf.flip();


            String keyPem = StandardCharsets.US_ASCII.decode(keyBuf).toString();
            String crtPem = StandardCharsets.US_ASCII.decode(crtBuf).toString();


            Path keyPath = Path.of(name + ".key");
            Path crtPath = Path.of(name + ".crt");
            try (FileOutputStream fos = new FileOutputStream(keyPath.toFile())) {
                fos.write(keyPem.getBytes(StandardCharsets.US_ASCII));
            }
            try (FileOutputStream fos = new FileOutputStream(crtPath.toFile())) {
                fos.write(crtPem.getBytes(StandardCharsets.US_ASCII));
            }
            System.out.println("Saved: " + keyPath + ", " + crtPath);
        }
    }


    private static void readFully(SocketChannel ch, ByteBuffer buf) throws Exception {
        while (buf.hasRemaining()) {
            int n = ch.read(buf);
            if (n == -1) throw new RuntimeException("Connection closed while reading");
        }
    }
}