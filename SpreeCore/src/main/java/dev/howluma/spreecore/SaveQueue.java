package dev.howluma.spreecore;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Writes SpreeCore's files on one background thread, so a slow disk does not hold up the server tick. Callers hand over
 * data that nothing else changes. Files are written in the order of the calls, and a newer version of a file replaces an
 * older one that is still waiting. Before open() and after close() everything is written at once by the caller.
 */
public final class SaveQueue {
    /** Writes the contents of a file. It runs on the background thread. */
    @FunctionalInterface
    public interface Body {
        void write(OutputStream out) throws IOException;
    }

    /** Receives the reason when a file could not be written. It runs on the background thread. */
    @FunctionalInterface
    public interface Failure {
        void failed(Exception reason);
    }

    private record Save(Body body, Failure failure) {
    }

    private static final Map<Path, Save> WAITING = new LinkedHashMap<>();
    private static ExecutorService worker;

    private SaveQueue() {
    }

    static synchronized void open() {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "SpreeCore file writer");
                thread.setDaemon(true);
                return thread;
            });
        }
    }

    /** Writes everything that is waiting, then stops the thread. */
    static void close() {
        ExecutorService stopping;
        synchronized (SaveQueue.class) {
            stopping = worker;
            worker = null;
        }

        if (stopping != null) {
            stopping.shutdown();

            try {
                if (!stopping.awaitTermination(60L, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("SpreeCore files were still being written after 60 seconds");
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** Waits until everything handed over so far is on disk. */
    static void flush() {
        CompletableFuture<Void> done;
        synchronized (SaveQueue.class) {
            if (worker == null) {
                return;
            }

            done = CompletableFuture.runAsync(() -> {
            }, worker);
        }

        done.join();
    }

    /** Replaces the whole file. A failure leaves the old file as it was. */
    static void write(Path file, Body body, Failure failure) {
        Path target = file.toAbsolutePath();
        synchronized (SaveQueue.class) {
            if (worker != null) {
                if (WAITING.put(target, new Save(body, failure)) == null) {
                    worker.execute(() -> next(target));
                }

                return;
            }
        }

        replace(target, new Save(body, failure));
    }

    /** Adds text to the end of the file. */
    static void append(Path file, String text, Failure failure) {
        Runnable task = () -> {
            try {
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException | RuntimeException reason) {
                failure.failed(reason);
            }
        };
        synchronized (SaveQueue.class) {
            if (worker != null) {
                worker.execute(task);
                return;
            }
        }

        task.run();
    }

    private static void next(Path file) {
        Save save;
        synchronized (SaveQueue.class) {
            save = WAITING.remove(file);
        }

        if (save != null) {
            replace(file, save);
        }
    }

    private static void replace(Path file, Save save) {
        Path temporary = null;

        try {
            Files.createDirectories(file.getParent());
            temporary = file.resolveSibling(file.getFileName() + ".tmp");

            try (OutputStream out = Files.newOutputStream(temporary)) {
                save.body.write(out);
            }

            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException reason) {
            save.failure.failed(reason);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                }
            }
        }
    }
}
