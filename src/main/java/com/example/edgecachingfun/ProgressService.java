package com.example.edgecachingfun;

import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class ProgressService {

    private int percentComplete = 0;
    private boolean running = false;
    private long lastUpdatedEpochMillis = System.currentTimeMillis();
    private long lastReportedSecondsAgo = 0;

    public synchronized ProgressState getState() {
        return buildState();
    }

    public synchronized ProgressState start() {
        if (percentComplete < 100 && !running) {
            running = true;
        }
        return buildState();
    }

    public synchronized ProgressState stop() {
        if (running) {
            updateSecondsAgo();
            running = false;
        }
        return buildState();
    }

    public synchronized ProgressState reset() {
        percentComplete = 0;
        running = false;
        return buildState();
    }

    @Scheduled(fixedRate = 20_000L)
    public synchronized void tick() {
        if (!running || percentComplete >= 100) {
            return;
        }

        int increment = ThreadLocalRandom.current().nextInt(1, 11);
        percentComplete = Math.min(100, percentComplete + increment);
        if (percentComplete >= 100) {
            running = false;
        }
        touch();
    }

    private void touch() {
        lastUpdatedEpochMillis = System.currentTimeMillis();
    }

    private void updateSecondsAgo() {
        long nowMillis = System.currentTimeMillis();
        lastReportedSecondsAgo = Math.max(0L, (nowMillis - lastUpdatedEpochMillis) / 1000L);
    }

    private ProgressState buildState() {
        if (running) {
            updateSecondsAgo();
        }
        String lastUpdatedTimestamp = Instant.ofEpochMilli(lastUpdatedEpochMillis).toString();
        return new ProgressState(percentComplete, running, lastUpdatedTimestamp, lastReportedSecondsAgo);
    }

}
