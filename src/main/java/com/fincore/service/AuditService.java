package com.fincore.service;

import com.fincore.model.AuditEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Asynchronous audit logger backed by a single-threaded ExecutorService and Java NIO.
 */
public class AuditService {
    private final Path logFile;
    private final ExecutorService executor;
    private final List<AuditEvent> memoryLog = new CopyOnWriteArrayList<>();

    public AuditService(Path logFile) {
        this.logFile = logFile;
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "fincore-audit-writer");
            t.setDaemon(true);
            return t;
        });
        initLogDirectory();
    }

    private void initLogDirectory() {
        try {
            if (logFile.getParent() != null) {
                Files.createDirectories(logFile.getParent());
            }
        } catch (IOException e) {
            System.err.println("Warning: could not create audit log directory: " + e.getMessage());
        }
    }

    public void logAsync(String action, String accountId, String details) {
        AuditEvent event = new AuditEvent(Instant.now(), action, accountId, details);
        memoryLog.add(event);
        if (!executor.isShutdown()) {
            executor.submit(() -> writeToFile(event));
        }
    }

    private void writeToFile(AuditEvent event) {
        try {
            Files.writeString(
                    logFile,
                    event.toLogLine() + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            System.err.println("Audit write failed: " + e.getMessage());
        }
    }

    public List<AuditEvent> getRecentEvents() {
        return Collections.unmodifiableList(new ArrayList<>(memoryLog));
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
