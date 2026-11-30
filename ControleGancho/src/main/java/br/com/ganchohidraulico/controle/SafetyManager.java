package br.com.ganchohidraulico.controle;

import java.util.concurrent.atomic.AtomicLong;

final class SafetyManager {
    private final AtomicLong generation = new AtomicLong();
    private volatile boolean moving;

    long begin() {
        moving = true;
        return generation.incrementAndGet();
    }
    void halt() {
        moving = false;
        generation.incrementAndGet();
    }
    boolean active(long ticket) { return moving && generation.get() == ticket; }
    boolean moving() { return moving; }
    static int speed(int value) { return Math.max(0, Math.min(255, value)); }
}
