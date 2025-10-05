package com.example.keys.server;

import org.bouncycastle.jce.provider.BouncyCastleProvider;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.Security;
import java.util.*;
import java.util.concurrent.*;

public class KeyServer implements Runnable {
    private final KeyServerConfig cfg;
    private final PrivateKey issuerKey;
    private final CertificateGenerator generator;


    private final Selector selector;
    private final ServerSocketChannel server;


    private final ExecutorService workers;
    private final NameRegistry registry = new NameRegistry();


    private static final int MAX_NAME = 4096;


    private static class ConnState {
        final SocketChannel ch;
        final ByteBuffer in = ByteBuffer.allocateDirect(8192);
        ByteBuffer out;
        boolean closed;

        ConnState(SocketChannel ch) {
            this.ch = ch;
        }
    }

    public KeyServer(KeyServerConfig cfg) throws Exception {
        this.cfg = cfg;
        Security.addProvider(new BouncyCastleProvider());
        this.issuerKey = PemUtils.readPrivateKey(cfg.signingKeyPem());
        this.generator = new CertificateGenerator(issuerKey, cfg.issuerDn(), cfg.rsaBits());
        this.selector = Selector.open();
        this.server = ServerSocketChannel.open();
        server.configureBlocking(false);
        server.bind(new InetSocketAddress(cfg.port()));
        server.register(selector, SelectionKey.OP_ACCEPT);
        this.workers = Executors.newFixedThreadPool(cfg.workerThreads(), r -> {
            Thread t = new Thread(r, "keygen-worker");
            t.setDaemon(true);
            return t;
        });
        System.out.printf("KeyServer started on port %d, workers=%d\n", cfg.port(), cfg.workerThreads());
    }

    @Override
    public void run() {
        try {
            loop();
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            try {
                selector.close();
                server.close();
            } catch (IOException ignored) {
            }
            workers.shutdown();
        }
    }

    private void loop() throws IOException {
        while (true) {
            selector.select();
            Iterator<SelectionKey> it = selector.selectedKeys().iterator();
            while (it.hasNext()) {
                SelectionKey key = it.next();
                it.remove();

                try {
                    if (key == null || !key.isValid()) continue;
                    if (key.isAcceptable()) {
                        accept();
                        continue;
                    }
                    ConnState st = (ConnState) key.attachment();
                    if (st == null) continue;
                    if (key.isReadable()) onRead(key, st);
                    if (key.isValid() && key.isWritable()) onWrite(key, st);
                } catch (CancelledKeyException cke) {
                    try {
                        if (key != null) key.cancel();
                    } catch (Exception ignored) {
                    }
                    try {
                        if (key != null && key.channel() instanceof SocketChannel sc) sc.close();
                    } catch (Exception ignored) {
                    }
                } catch (IOException ex) {
                    try {
                        if (key != null) key.cancel();
                    } catch (Exception ignored) {
                    }
                    try {
                        if (key != null && key.channel() instanceof SocketChannel sc) sc.close();
                    } catch (Exception ignored) {
                    }
                }

            }
        }
    }

    private void accept() throws IOException {
        SocketChannel ch = server.accept();
        if (ch == null) return;
        ch.configureBlocking(false);
        SelectionKey k = ch.register(selector, SelectionKey.OP_READ);
        k.attach(new ConnState(ch));
    }

    private void onRead(SelectionKey key, ConnState st) throws IOException {
        int n = st.ch.read(st.in);
        if (n == -1) {
            closeKey(key, st);
            return;
        }
        st.in.flip();
        int nul = -1;
        for (int i = st.in.position(); i < st.in.limit(); i++) {
            if (st.in.get(i) == 0) {
                nul = i;
                break;
            }
            if (i - st.in.position() > MAX_NAME) {
                closeKey(key, st);
                return;
            }
        }
        if (nul == -1) {
            st.in.compact();
            return;
        }
        int len = nul - st.in.position();
        byte[] nameBytes = new byte[len];
        st.in.get(nameBytes);
        st.in.get();
        String name = new String(nameBytes, StandardCharsets.US_ASCII);
        st.in.compact();
        handleNameRequest(key, st, name);
    }

    private void handleNameRequest(SelectionKey key, ConnState st, String name) {
        System.out.println("Request for name: " + name);
        CompletableFuture<NameRegistry.Result> fut = registry.registerOrSubscribe(name, st.ch, () -> {
            try {
                var gen = generator.generateForSubject(name);
                return new NameRegistry.Result(
                        gen.privateKeyPem().getBytes(StandardCharsets.US_ASCII),
                        gen.certPem().getBytes(StandardCharsets.US_ASCII)
                );
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, workers);


        fut.whenComplete((res, err) -> {
            if (err != null) {
                try {
                    st.ch.close();
                } catch (IOException ignored) {
                }
                return;
            }
            List<SocketChannel> waiters = registry.takeWaiters(name);
            for (SocketChannel w : waiters) {
                enqueueWrite(w, res);
            }
            selector.wakeup();
        });
    }

    private void enqueueWrite(SocketChannel ch, NameRegistry.Result res) {
        try {
            if (ch == null || !ch.isOpen()) return;
            SelectionKey k = ch.keyFor(selector);
            if (k == null || !k.isValid()) return;
            ConnState st = (ConnState) k.attachment();
            byte[] kpem = res.keyPem;
            byte[] cpem = res.crtPem;
            ByteBuffer buf = ByteBuffer.allocate(8 + kpem.length + cpem.length);
            buf.putInt(kpem.length).put(kpem).putInt(cpem.length).put(cpem).flip();
            st.out = buf;
            if (k.isValid()) k.interestOps(k.interestOps() | SelectionKey.OP_WRITE);
        } catch (CancelledKeyException ignored) {
        }
    }

    private void onWrite(SelectionKey key, ConnState st) throws IOException {
        if (st.out == null) {
            key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
            return;
        }
        st.ch.write(st.out);
        if (!st.out.hasRemaining()) {
            st.out = null;
            key.interestOps(key.interestOps() & ~SelectionKey.OP_WRITE);
            closeKey(key, st);
        }
    }


    private void closeKey(SelectionKey key, ConnState st) throws IOException {
        key.cancel();
        st.ch.close();
    }
}