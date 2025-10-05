package com.example.keys.server;

import java.nio.channels.SocketChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;


public class NameRegistry {
    public static final class Result {
        public final byte[] keyPem;
        public final byte[] crtPem;

        public Result(byte[] k, byte[] c) {
            this.keyPem = k;
            this.crtPem = c;
        }
    }


    private static final class Entry {
        final CompletableFuture<Result> future = new CompletableFuture<>();
        final List<SocketChannel> waiters = new ArrayList<>();
        final AtomicBoolean started = new AtomicBoolean(false);
    }


    private final Map<String, Entry> map = new ConcurrentHashMap<>();


    public CompletableFuture<Result> registerOrSubscribe(String name, SocketChannel ch, Callable<Result> generator, Executor exec) {
        Entry e = map.computeIfAbsent(name, k -> new Entry());
        synchronized (e) {
            e.waiters.add(ch);
        }
        if (e.started.compareAndSet(false, true)) {
            CompletableFuture.supplyAsync(() -> {
                try {
                    return generator.call();
                } catch (Exception ex) {
                    throw new CompletionException(ex);
                }
            }, exec).whenComplete((res, err) -> {
                if (err != null) e.future.completeExceptionally(err);
                else e.future.complete(res);
            });
        }
        return e.future;
    }


    public List<SocketChannel> takeWaiters(String name) {
        Entry e = map.get(name);
        if (e == null) return List.of();
        synchronized (e) {
            List<SocketChannel> w = new ArrayList<>(e.waiters);
            e.waiters.clear();
            return w;
        }
    }
}