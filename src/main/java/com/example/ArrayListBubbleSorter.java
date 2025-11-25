package com.example;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;


public class ArrayListBubbleSorter implements Runnable {
    private final List<String> list;
    private final int delayMs;
    private final AtomicLong steps;
    private final AtomicBoolean running;


    public ArrayListBubbleSorter(List<String> list, int delayMs, AtomicLong steps, AtomicBoolean running) {
        this.list = list;
        this.delayMs = delayMs;
        this.steps = steps;
        this.running = running;
    }

    @Override
    public void run() {
        try {
            while (running.get()) {
                int n;
                synchronized (list) {
                    n = list.size();
                }
                if (n < 2) {
                    Thread.sleep(delayMs);
                    continue;
                }
                for (int i = 0; i < n - 1 && running.get(); i++) {
                    Thread.sleep(Math.max(1, delayMs));
                    boolean needSwap;
                    synchronized (list) {
                        steps.incrementAndGet();
                        if (i >= list.size() - 1) continue;
                        String a = list.get(i);
                        String b = list.get(i + 1);
                        needSwap = a.compareTo(b) > 0;
                        if (needSwap) Collections.swap(list, i, i + 1);
                    }
                }
            }
        } catch (InterruptedException ignored) {
        }
    }
}
