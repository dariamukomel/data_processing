package com.example.keys;

import com.example.keys.server.KeyServer;
import com.example.keys.server.KeyServerConfig;
import org.junit.jupiter.api.*;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.time.Duration;


public class KeyGenTest {

    private static final int PORT = 9091;

    private static ExecutorService daemon;

    @BeforeAll
    static void setupPool() {
        daemon = Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "daemon");
            t.setDaemon(true);
            return t;
        });
    }

    @AfterAll
    static void tearDownPool() {
        if (daemon != null) daemon.shutdownNow();
    }

    @Test
    void serverWithManyClients() throws Exception {
        Path projectRoot = Paths.get("").toAbsolutePath();

        Path issuerKey = projectRoot.resolve("issuer.key");
        Path issuerCrt = projectRoot.resolve("issuer.crt");
        Assertions.assertTrue(Files.exists(issuerKey), "issuer.key не найден в корне проекта");
        Assertions.assertTrue(Files.exists(issuerCrt), "issuer.crt не найден в корне проекта");

        assertPortFreeOrFail(PORT);

        KeyServerConfig cfg = new KeyServerConfig(
                PORT,
                8,
                "CN=Test Issuer, O=KeyGen",
                issuerKey,
                issuerCrt,
                8192
        );
        daemon.submit(() -> {
            try {
                new KeyServer(cfg).run();
            } catch (Exception e) {
                e.printStackTrace();
                throw new RuntimeException(e);
            }
        });

        waitServerListening("127.0.0.1", PORT, Duration.ofSeconds(30));

        Path tempRoot = Files.createTempDirectory("keygen");
        Path clientDupA = Files.createDirectories(tempRoot.resolve("dupA"));
        Path clientDupB = Files.createDirectories(tempRoot.resolve("dupB"));
        List<Path> others = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            others.add(Files.createDirectories(tempRoot.resolve("user" + i)));
        }
        Path slow = Files.createDirectories(tempRoot.resolve("slow"));
        Path crash = Files.createDirectories(tempRoot.resolve("crash"));

        List<ProcessBuilder> builders = new ArrayList<>();

        builders.add(clientPb(clientDupA, "127.0.0.1", PORT, "same"));
        builders.add(clientPb(clientDupB, "127.0.0.1", PORT, "same", "--delay-sec", "1"));

        for (int i = 0; i < others.size(); i++) {
            builders.add(clientPb(others.get(i), "127.0.0.1", PORT, "user" + i));
        }

        builders.add(clientPb(slow, "127.0.0.1", PORT, "slow", "--delay-sec", "3"));

        builders.add(clientPb(crash, "127.0.0.1", PORT, "crashy", "--exit-after-send"));

        List<Process> procs = new ArrayList<>(builders.size());
        for (ProcessBuilder pb : builders) {
            procs.add(pb.start());
        }

        waitAll(procs, Duration.ofMinutes(15));

        for (Process p : procs) {
            int code = p.exitValue();
            Assertions.assertEquals(0, code, "Client exited with non-zero code: " + code);
        }

        String keyA = Files.readString(clientDupA.resolve("same.key"));
        String keyB = Files.readString(clientDupB.resolve("same.key"));
        String crtA = Files.readString(clientDupA.resolve("same.crt"));
        String crtB = Files.readString(clientDupB.resolve("same.crt"));

        Assertions.assertEquals(keyA, keyB, "Private keys for the same name differ");
        Assertions.assertEquals(crtA, crtB, "Certificates for the same name differ");
    }


    private static void assertPortFreeOrFail(int port) throws IOException {
        try (ServerSocket ss = new ServerSocket(port)) {
        } catch (IOException inUse) {
            Assertions.fail("Порт " + port + " уже занят.");
        }
    }

    private static void waitServerListening(String host, int port, Duration timeout) throws Exception {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (System.nanoTime() < deadline) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 500);
                return;
            } catch (IOException ignored) {
                Thread.sleep(200);
            }
        }
        Assertions.fail("Сервер не начал слушать " + host + ":" + port + " за " + timeout.toSeconds() + "с");
    }

    private static ProcessBuilder clientPb(Path workingDir, String host, int port, String name, String... extraArgs) {
        String cp = System.getProperty("java.class.path");
        List<String> cmd = new ArrayList<>();
        cmd.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
        cmd.add("-cp");
        cmd.add(cp);
        cmd.add("com.example.keys.client.MainClient");
        cmd.add(host);
        cmd.add(Integer.toString(port));
        cmd.add(name);
        for (String a : extraArgs) cmd.add(a);

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(workingDir.toFile());
        pb.redirectOutput(workingDir.resolve("client.out.txt").toFile());
        pb.redirectError(workingDir.resolve("client.err.txt").toFile());
        return pb;
    }

    private static void waitAll(List<Process> procs, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        for (Process p : procs) {
            long remainMs = Math.max(1, TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()));
            if (!p.waitFor(remainMs, TimeUnit.MILLISECONDS)) {
                p.destroyForcibly();
                Assertions.fail("Клиент не завершился вовремя (таймаут " + timeout.toMinutes() + " мин.)");
            }
        }
    }
}
