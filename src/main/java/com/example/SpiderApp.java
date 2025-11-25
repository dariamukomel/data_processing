package com.example;


import java.net.URI;
import java.time.Duration;
import java.util.List;


public class SpiderApp {
    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: <baseUrl> [deadlineSeconds]\n");
        }


        String baseUrl = args.length >= 1 ? args[0] : "http://localhost:8080";
        long deadlineSeconds = args.length >= 2 ? parseLongOrDefault(args[1], 120L) : 120L;


        try {
            URI base = URI.create(baseUrl);
            Spider spider = new Spider(base, Duration.ofSeconds(deadlineSeconds));
            List<String> messages = spider.crawlAll("/");
            messages.forEach(System.out::println);
            System.out.println(messages.size());
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }


    private static long parseLongOrDefault(String s, long def) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }
}