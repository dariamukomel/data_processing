package com.example;


import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;


import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;


public class Spider {
    private final URI base;
    private final Duration deadline;
    private final HttpClient client;
    private final ObjectMapper mapper = new ObjectMapper();


    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();


    private final Set<String> visited = ConcurrentHashMap.newKeySet();
    private final List<String> messages = Collections.synchronizedList(new ArrayList<>());


    private final AtomicInteger inFlight = new AtomicInteger(0);
    private final CompletableFuture<Void> allDone = new CompletableFuture<>();
    private final AtomicBoolean accepting = new AtomicBoolean(true);


    public Spider(URI base, Duration deadline) {
        this.base = base;
        this.deadline = deadline;
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    public List<String> crawlAll(String initialPath) throws InterruptedException, TimeoutException {
        long endNanos = System.nanoTime() + deadline.toNanos();

        submitIfAccepting(() -> crawlPath(initialPath, endNanos));


        try {
            allDone.get(deadline.toMillis(), TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            e.printStackTrace();
        } catch (TimeoutException te) {
            accepting.set(false);
            throw te;
        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }


        synchronized (messages) {
            messages.sort(String::compareTo);
            return new ArrayList<>(messages);
        }
    }

    private void submitIfAccepting(Runnable task) {
        if (!accepting.get()) return;
        inFlight.incrementAndGet();
        executor.submit(() -> {
            try {
                task.run();
            } finally {
                if (inFlight.decrementAndGet() == 0) {
                    allDone.complete(null);
                }
            }
        });
    }

    private void crawlPath(String path, long endNanos) {
        if (System.nanoTime() > endNanos) {
            accepting.set(false);
            return;
        }
        if (!visited.add(path)) {
            return;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(resolve(path))
                    .GET()
                    .timeout(Duration.ofSeconds(13))
                    .build();


            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return;
            }


            JsonNode root = mapper.readTree(response.body());
            JsonNode msgNode = root.get("message");
            if (msgNode != null && !msgNode.isNull()) {
                messages.add(msgNode.asText());
            }
            JsonNode succ = root.get("successors");
            if (succ != null && succ.isArray()) {
                for (JsonNode s : succ) {
                    if (System.nanoTime() > endNanos) {
                        accepting.set(false);
                        break;
                    }
                    String next = s.asText();
                    submitIfAccepting(() -> crawlPath(next, endNanos));
                }
            }
        } catch (IOException | InterruptedException e) {

        }
    }

    private URI resolve(String path) {
        if (path == null || path.isEmpty()) {
            return base;
        }
        try {
            URI p = URI.create(path);
            return p.isAbsolute() ? p : base.resolve(p);
        } catch (IllegalArgumentException ex) {
            return base;
        }
    }
}