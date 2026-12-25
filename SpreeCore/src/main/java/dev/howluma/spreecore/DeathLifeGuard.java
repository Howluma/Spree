package dev.howluma.spreecore;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class DeathLifeGuard {
    private final Map<UUID, DeathLifeGuard.Entry> processed = new HashMap<>();

    DeathLifeGuard.Snapshot begin(UUID playerId, int currentStreak, int tick, long nowMillis) {
        if (this.processed.containsKey(playerId)) {
            return null;
        }

        DeathLifeGuard.Snapshot snapshot = new DeathLifeGuard.Snapshot(currentStreak, tick, nowMillis);
        this.processed.put(playerId, new DeathLifeGuard.Entry(snapshot));
        return snapshot;
    }

    DeathLifeGuard.Snapshot snapshot(UUID playerId) {
        DeathLifeGuard.Entry entry = this.processed.get(playerId);
        return entry == null ? null : entry.snapshot;
    }

    boolean firstDuplicate(UUID playerId) {
        DeathLifeGuard.Entry entry = this.processed.get(playerId);
        if (entry != null && !entry.warned) {
            entry.warned = true;
            return true;
        } else {
            return false;
        }
    }

    void respawn(UUID playerId) {
        this.processed.remove(playerId);
    }

    void join(UUID playerId, boolean dead) {
        if (!dead) {
            this.respawn(playerId);
        }
    }

    void shutdown() {
        this.processed.clear();
    }

    private static final class Entry {
        final DeathLifeGuard.Snapshot snapshot;
        boolean warned;

        Entry(DeathLifeGuard.Snapshot snapshot) {
            this.snapshot = snapshot;
        }
    }

    record Snapshot(int streakBeforeDeath, int tick, long timestampMillis) {
    }
}
