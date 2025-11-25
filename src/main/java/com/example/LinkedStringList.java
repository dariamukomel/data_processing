package com.example;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.locks.ReentrantLock;


public class LinkedStringList implements Iterable<String> {
    final Node head;
    final Node tail;


    public LinkedStringList() {
        head = new Node(null);
        tail = new Node(null);
        head.next = tail;
        tail.prev = head;
    }

    public void pushFront(String s) {
        head.lock();
        try {
            Node first = head.next;
            first.lock();
            try {
                Node n = new Node(s);
                n.prev = head;
                n.next = first;
                head.next = n;
                first.prev = n;
            } finally {
                first.unlock();
            }
        } finally {
            head.unlock();
        }
    }

    public List<String> snapshot() {
        List<String> out = new ArrayList<>();
        Node cur = head;
        cur.lock();
        try {
            Node nxt = cur.next;
            while (true) {
                nxt.lock();
                try {
                    if (nxt == tail) break;
                    out.add(nxt.value);
                    Node nn = nxt.next;
                    cur.unlock();
                    cur = nxt;
                    nxt = nn;
                } finally {
                }
            }
        } finally {
            try {
                cur.unlock();
            } catch (IllegalMonitorStateException ignored) {
            }
            try {
                tail.unlock();
            } catch (IllegalMonitorStateException ignored) {
            }
        }
        return out;
    }

    @Override
    public Iterator<String> iterator() {
        return new Iterator<>() {
            Node prev = null;
            Node cur = head;

            {
                cur.lock();
            }

            @Override
            public boolean hasNext() {
                Node n = cur.next;
                n.lock();
                boolean has = n != tail;
                if (prev != null) prev.unlock();
                prev = cur;
                cur = n;
                return has;
            }

            @Override
            public String next() {
                if (cur == tail) throw new NoSuchElementException();
                return cur.value;
            }
        };
    }

    static final class Node {
        final ReentrantLock lock = new ReentrantLock();
        String value;
        Node prev, next;

        Node(String value) {
            this.value = value;
        }

        void lock() {
            lock.lock();
        }

        void unlock() {
            if (lock.isHeldByCurrentThread()) lock.unlock();
        }
    }
}
