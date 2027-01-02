package dev.howluma.spreecore.rules;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public final class OverflowStore {
    private static final int SCHEMA_VERSION = 1;
    private final Path directory;

    public OverflowStore(Path directory) throws IOException {
        this.directory = Objects.requireNonNull(directory, "directory").toAbsolutePath().normalize();
        Files.createDirectories(this.directory);
        if (!Files.isDirectory(this.directory)) {
            throw new IOException("Overflow storage is not a directory: " + this.directory);
        }
    }

    public List<ItemStack> load(UUID playerId) throws IOException {
        Path file = this.fileFor(playerId);

        String contents;
        try {
            contents = Files.readString(file, StandardCharsets.UTF_8);
        } catch (NoSuchFileException missing) {
            return new ArrayList<>();
        }

        YamlConfiguration data = new YamlConfiguration();

        try {
            data.loadFromString(contents);
            if (!Integer.valueOf(1).equals(data.get("schema-version"))) {
                throw new IOException("Unsupported or missing overflow schema in " + file);
            }

            if (!playerId.toString().equals(data.getString("player"))) {
                throw new IOException("Overflow player identity does not match " + file);
            }

            if (data.get("items") instanceof List<?> values) {
                ArrayList result = new ArrayList(values.size());

                for (int i = 0; i < values.size(); i++) {
                    if (!(values.get(i) instanceof ItemStack item)) {
                        throw new IOException("Invalid overflow item at index " + i + " in " + file);
                    }

                    requireValidItem(item, i);
                    result.add(item.clone());
                }

                return result;
            } else {
                throw new IOException("Overflow items must be a list in " + file);
            }
        } catch (InvalidConfigurationException | RuntimeException invalid) {
            throw new IOException("Cannot decode overflow storage " + file, invalid);
        }
    }

    public void save(UUID playerId, List<ItemStack> items) throws IOException {
        Objects.requireNonNull(items, "items");
        Path target = this.fileFor(playerId);

        byte[] bytes;
        try {
            List<ItemStack> snapshot = new ArrayList<>(items.size());

            for (int i = 0; i < items.size(); i++) {
                ItemStack item = items.get(i);
                requireValidItem(item, i);
                snapshot.add(item.clone());
            }

            YamlConfiguration data = new YamlConfiguration();
            data.set("schema-version", 1);
            data.set("player", playerId.toString());
            data.set("items", snapshot);
            bytes = data.saveToString().getBytes(StandardCharsets.UTF_8);
        } catch (RuntimeException invalid) {
            throw new IOException("Cannot serialize overflow storage for " + playerId, invalid);
        }

        Path temporary = Files.createTempFile(this.directory, playerId + ".", ".tmp");

        try {
            try (FileChannel channel = FileChannel.open(
                    temporary, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING
                )) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);

                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }

                channel.force(true);
            }

            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException var18) {
            }
        }
    }

    public void append(UUID playerId, List<ItemStack> items) throws IOException {
        Objects.requireNonNull(items, "items");
        if (!items.isEmpty()) {
            List<ItemStack> combined = this.load(playerId);
            combined.addAll(items);
            this.save(playerId, combined);
        }
    }

    private Path fileFor(UUID playerId) {
        return this.directory.resolve(Objects.requireNonNull(playerId, "playerId") + ".yml");
    }

    private static void requireValidItem(ItemStack item, int index) throws IOException {
        if (item == null || item.getType().isAir() || item.getAmount() <= 0) {
            throw new IOException("Invalid empty overflow item at index " + index);
        }
    }
}
