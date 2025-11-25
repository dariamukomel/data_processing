package com.example;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;


public class App {
    public static void main(String[] args) throws Exception {
        Config cfg = Config.fromArgs(args);
        System.out.printf("Mode: %s | workers=%d | delayMs=%d | printEvery=%ds\n",
                cfg.mode, cfg.workers, cfg.delayMs, cfg.printPeriodSec);


        if (cfg.mode == Mode.LINKED) runLinked(cfg);
        else runArrayList(cfg);
    }

    private static void runLinked(Config cfg) throws Exception {
        LinkedStringList list = new LinkedStringList();
        AtomicLong steps = new AtomicLong();
        AtomicBoolean running = new AtomicBoolean(true);

        Thread input = new Thread(new LineReader(list, null, cfg), "stdin-reader");
        input.setDaemon(true);
        input.start();

        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < cfg.workers; i++) {
            Thread t = new Thread(new LinkedBubbleSorter(list, cfg.delayMs, steps, running), "sorter-" + i);
            t.setDaemon(true);
            t.start();
            workers.add(t);
        }

        StatsPrinter stats = new StatsPrinter(steps, cfg);
        stats.setDaemon(true);
        stats.start();

        input.join();
        running.set(false);
        System.out.println("Exiting...");
    }

    private static void runArrayList(Config cfg) throws Exception {
        List<String> array = Collections.synchronizedList(new ArrayList<>());
        AtomicLong steps = new AtomicLong();
        AtomicBoolean running = new AtomicBoolean(true);

        Thread input = new Thread(new LineReader(null, array, cfg), "stdin-reader");
        input.setDaemon(true);
        input.start();

        List<Thread> workers = new ArrayList<>();
        for (int i = 0; i < cfg.workers; i++) {
            Thread t = new Thread(new ArrayListBubbleSorter(array, cfg.delayMs, steps, running), "sorter-" + i);
            t.setDaemon(true);
            t.start();
            workers.add(t);
        }

        StatsPrinter stats = new StatsPrinter(steps, cfg);
        stats.setDaemon(true);
        stats.start();

        input.join();
        running.set(false);
        System.out.println("Exiting...");
    }

    enum Mode {LINKED, ARRAYLIST}


    static final class Config {
        final Mode mode;
        final int workers;
        final int delayMs;
        final int printPeriodSec;


        Config(Mode mode, int workers, int delayMs, int printPeriodSec) {
            this.mode = mode;
            this.workers = workers;
            this.delayMs = delayMs;
            this.printPeriodSec = printPeriodSec;
        }

        static Config fromArgs(String[] args) {
            Mode mode = Mode.LINKED;
            int workers = 2;
            int delay = 500;
            int printEvery = 5;
            for (String a : args) {
                if (a.equalsIgnoreCase("--array")) mode = Mode.ARRAYLIST;
                else if (a.startsWith("--workers=")) workers = Integer.parseInt(a.substring(10));
                else if (a.startsWith("--delayMs=")) delay = Integer.parseInt(a.substring(10));
                else if (a.startsWith("--printEverySec=")) printEvery = Integer.parseInt(a.substring(17));
            }
            return new Config(mode, workers, delay, printEvery);
        }
    }

    static final class StatsPrinter extends Thread {
        private final AtomicLong steps;
        private final int printPeriodSec;
        private long last = 0;

        public StatsPrinter(AtomicLong steps, Config cfg) {
            this.steps = steps;
            this.printPeriodSec = cfg.printPeriodSec;
            setName("stats-printer");
        }

        @Override
        public void run() {
            try {
                while (true) {
                    Thread.sleep(Duration.ofSeconds(printPeriodSec));
                    long cur = steps.get();
                    long delta = cur - last;
                    last = cur;
                    System.out.printf("[stats] totalSteps=%d (+%d in last %ds)\n", cur, delta, printPeriodSec);
                }
            } catch (InterruptedException ignored) {
            }
        }
    }
}