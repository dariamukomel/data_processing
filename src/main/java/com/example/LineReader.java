package com.example;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;


class LineReader implements Runnable {
    private final LinkedStringList linked;
    private final List<String> array;
    private final App.Config cfg;


    LineReader(LinkedStringList linked, List<String> array, App.Config cfg) {
        this.linked = linked;
        this.array = array;
        this.cfg = cfg;
    }

    @Override
    public void run() {
        System.out.println("Введите строки. Пустая строка — вывести текущее состояние.");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(System.in))) {
            while (true) {
                String line = br.readLine();
                if (line == null) return;
                if (line.isEmpty()) {
                    printList();
                    continue;
                }
                for (String chunk : split80(line)) {
                    if (linked != null) linked.pushFront(chunk);
                    else {
                        synchronized (array) {
                            array.add(0, chunk);
                        }
                    }
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static List<String> split80(String s) {
        List<String> chunks = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            int end = Math.min(i + 80, s.length());
            chunks.add(s.substring(i, end));
            i = end;
        }
        if (chunks.isEmpty()) chunks.add("");
        return chunks;
    }

    private void printList() {
        if (linked != null) {
            List<String> snapshot = linked.snapshot();
            System.out.println("[LIST] (" + snapshot.size() + ")");
            for (String s : snapshot) System.out.println(s);
        } else {
            List<String> snapshot;
            synchronized (array) {
                snapshot = new ArrayList<>(array);
            }
            System.out.println("[LIST] (" + snapshot.size() + ")");
            for (String s : snapshot) System.out.println(s);
        }
    }
}
