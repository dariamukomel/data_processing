package com.example;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

public class LinkedBubbleSorter implements Runnable {
    private final LinkedStringList list;
    private final int delayMs;
    private final AtomicLong steps;
    private final AtomicBoolean running;

    private int passSkip = 0;

    public LinkedBubbleSorter(LinkedStringList list, int delayMs, AtomicLong steps, AtomicBoolean running) {
        this.list = list;
        this.delayMs = delayMs;
        this.steps = steps;
        this.running = running;
        long tid = Thread.currentThread().getId();
        this.passSkip = (int) (tid % 7);
    }

    @Override
    public void run() {
        try {
            while (running.get()) {
                LinkedStringList.Node prev = list.head;
                int skip = passSkip;
                while (skip > 0 && prev.next != list.tail) {
                    prev = prev.next;
                    skip--;
                }

                while (running.get()) {
                    Thread.sleep(Math.max(1, delayMs));

                    prev.lock();
                    LinkedStringList.Node a = prev.next; a.lock();
                    try {
                        if (a == list.tail) {
                            a.unlock(); prev.unlock();
                            break;
                        }
                        LinkedStringList.Node b = a.next; b.lock();
                        try {
                            if (b == list.tail) {
                                b.unlock(); a.unlock(); prev.unlock();
                                break;
                            }

                            steps.incrementAndGet();

                            if (a.value.compareTo(b.value) > 0) {
                                LinkedStringList.Node bNext = b.next; bNext.lock();
                                try {
                                    prev.next = b;  b.prev = prev;
                                    b.next = a;     a.prev = b;
                                    a.next = bNext; bNext.prev = a;
                                } finally {
                                    bNext.unlock();
                                }

                            }

                            prev.unlock();
                            prev = a;
                        } finally {
                            b.unlock();
                        }
                    } finally {
                        a.unlock();
                    }
                }

                passSkip = (passSkip + 1) % 11;
            }
        } catch (InterruptedException ignored) {

        }
    }
}
