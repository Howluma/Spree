package dev.howluma.spreecore.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class ExcessItemDrops {
    private static final int STAGED_PICKUP_DELAY = 32767;
    private static final int NORMAL_PICKUP_DELAY = 10;
    private final List<ExcessItemDrops.Drop> drops = new ArrayList<>();

    void stage(Player player, List<ItemStack> extras) {
        if (!extras.isEmpty()) {
            Location location = player.getLocation().clone();
            World world = Objects.requireNonNull(location.getWorld(), "Player has no world for excess items");
            UUID thrower = player.getUniqueId();

            for (ItemStack extra : extras) {
                ItemStack expected = extra.clone();
                int capturedBefore = this.drops.size();
                Item spawned = world.dropItem(location, expected.clone(), entity -> {
                    this.drops.add(new ExcessItemDrops.Drop(entity, expected));
                    entity.setPickupDelay(32767);
                    entity.setOwner(null);
                    entity.setThrower(thrower);
                });
                if (spawned == null) {
                    throw new ExcessItemDrops.Rejected("The world did not return an excess-item drop");
                }

                if (this.drops.size() != capturedBefore + 1
                    || !this.drops.getLast().entity().getUniqueId().equals(spawned.getUniqueId())) {
                    this.drops.add(new ExcessItemDrops.Drop(spawned, expected));
                    throw new ExcessItemDrops.Rejected("The world did not stage the expected excess-item entity");
                }

                verify(this.drops.getLast());
            }

            this.verify();
        }
    }

    void commit() {
        this.verify();

        for (ExcessItemDrops.Drop drop : this.drops) {
            drop.entity().setOwner(null);
            drop.entity().setPickupDelay(10);
        }
    }

    void freeze() {
        RuntimeException failure = null;

        for (ExcessItemDrops.Drop drop : this.drops) {
            try {
                drop.entity().setPickupDelay(32767);
            } catch (RuntimeException problem) {
                failure = append(failure, problem);
            }
        }

        if (failure != null) {
            throw failure;
        }
    }

    void discard() {
        RuntimeException failure = null;

        for (ExcessItemDrops.Drop drop : this.drops) {
            try {
                drop.entity().setPickupDelay(32767);
            } catch (RuntimeException problem) {
                failure = append(failure, problem);
            }

            try {
                drop.entity().remove();
                if (drop.entity().isValid() && !drop.entity().isDead()) {
                    throw new IllegalStateException("An excess-item drop could not be removed: " + drop.entity().getUniqueId());
                }
            } catch (RuntimeException problem) {
                failure = append(failure, problem);
            }
        }

        if (failure != null) {
            throw failure;
        }
    }

    private void verify() {
        for (ExcessItemDrops.Drop drop : this.drops) {
            verify(drop);
        }
    }

    private static void verify(ExcessItemDrops.Drop drop) {
        Item entity = drop.entity();
        if (entity.isValid() && !entity.isDead()) {
            if (!drop.expected().equals(entity.getItemStack())) {
                throw new ExcessItemDrops.Rejected("An excess-item spawn changed the stack or its metadata");
            }
        } else {
            throw new ExcessItemDrops.Rejected("An excess-item spawn was cancelled or rejected");
        }
    }

    private static RuntimeException append(RuntimeException previous, RuntimeException next) {
        if (previous == null) {
            return next;
        }

        previous.addSuppressed(next);
        return previous;
    }

    private record Drop(Item entity, ItemStack expected) {
    }

    static final class Rejected extends IllegalStateException {
        Rejected(String message) {
            super(message);
        }
    }
}
