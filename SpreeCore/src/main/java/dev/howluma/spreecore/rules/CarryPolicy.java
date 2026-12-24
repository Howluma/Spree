package dev.howluma.spreecore.rules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Map.Entry;
import org.bukkit.Material;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class CarryPolicy {
    private static final int MAX_CONTAINER_DEPTH = 16;
    private final Map<Material, Integer> limits;
    private final boolean countContainers;

    public CarryPolicy(Map<Material, Integer> limits, boolean countContainers) {
        Objects.requireNonNull(limits, "limits");
        EnumMap<Material, Integer> copy = new EnumMap<>(Material.class);
        limits.forEach((material, maximum) -> {
            Objects.requireNonNull(material, "limit material");
            Objects.requireNonNull(maximum, "limit maximum");
            if (maximum < 0) {
                throw new IllegalArgumentException("A carry limit cannot be negative: " + material);
            }

            copy.put(material, maximum);
        });
        this.limits = Collections.unmodifiableMap(copy);
        this.countContainers = countContainers;
    }

    public Map<Material, Integer> limits() {
        return this.limits;
    }

    public Map<Material, Long> count(ItemStack item) {
        return Collections.unmodifiableMap(this.countInternal(item, 0).counts());
    }

    public Map<Material, Long> count(Iterable<ItemStack> items) {
        Objects.requireNonNull(items, "items");
        EnumMap<Material, Long> total = new EnumMap<>(Material.class);

        for (ItemStack item : items) {
            merge(total, this.countInternal(item, 0).counts(), 1L);
        }

        return Collections.unmodifiableMap(total);
    }

    public int allowedAmount(ItemStack incoming, Map<Material, Long> held) {
        Objects.requireNonNull(held, "held");
        if (empty(incoming)) {
            return 0;
        }

        ItemStack unit = incoming.clone();
        unit.setAmount(1);
        CarryPolicy.Counted counted = this.countInternal(unit, 0);
        if (!counted.complete()) {
            return 0;
        }

        EnumMap<Material, Long> room = new EnumMap<>(Material.class);
        this.limits.forEach((material, maximum) -> {
            long used = Math.max(0L, held.getOrDefault(material, 0L));
            room.put(material, used >= maximum.intValue() ? 0L : maximum.intValue() - used);
        });
        return this.fittingAmount(incoming.getAmount(), counted.counts(), room);
    }

    public boolean worsensOverflow(Map<Material, Long> before, Map<Material, Long> after) {
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");

        for (Entry<Material, Integer> limit : this.limits.entrySet()) {
            long oldAmount = Math.max(0L, before.getOrDefault(limit.getKey(), 0L));
            long newAmount = Math.max(0L, after.getOrDefault(limit.getKey(), 0L));
            if (newAmount > limit.getValue().intValue() && newAmount > oldAmount) {
                return true;
            }
        }

        return false;
    }

    public CarryPolicy.TrimResult trim(ItemStack input, Map<Material, Long> remaining) {
        Objects.requireNonNull(remaining, "remaining");
        if (empty(input)) {
            return new CarryPolicy.TrimResult(null, List.of());
        }

        if (this.limits.isEmpty()) {
            return new CarryPolicy.TrimResult(input.clone(), List.of());
        }

        EnumMap<Material, Long> working = new EnumMap<>(Material.class);
        working.putAll(remaining);

        CarryPolicy.TrimResult result;
        try {
            result = this.trimInternal(input, working, 0);
        } catch (RuntimeException unreadableMetadata) {
            return overflowOnly(input);
        }

        remaining.clear();
        remaining.putAll(working);
        return result;
    }

    private CarryPolicy.TrimResult trimInternal(ItemStack input, Map<Material, Long> remaining, int depth) {
        if (empty(input)) {
            return new CarryPolicy.TrimResult(null, List.of());
        }

        CarryPolicy.ContainerContents container = this.containerContents(input);
        boolean nonemptyContainer = container != null && container.hasContents();
        if (nonemptyContainer && depth >= 16) {
            return overflowOnly(input);
        }

        if (nonemptyContainer && input.getAmount() > 1) {
            ItemStack unit = input.clone();
            unit.setAmount(1);
            CarryPolicy.Counted counted = this.countInternal(unit, depth);
            if (!counted.complete()) {
                return overflowOnly(input);
            }

            int keepAmount = this.fittingAmount(input.getAmount(), counted.counts(), remaining);
            if (keepAmount == 0) {
                return overflowOnly(input);
            }

            counted.counts()
                .forEach(
                    (material, quantity) -> remaining.put(material, this.budget(remaining, material) - quantity * keepAmount)
                );
            ItemStack kept = withAmount(input, keepAmount);
            List<ItemStack> overflow = keepAmount == input.getAmount()
                ? List.of()
                : List.of(withAmount(input, input.getAmount() - keepAmount));
            return new CarryPolicy.TrimResult(kept, overflow);
        } else {
            int keepAmount = input.getAmount();
            if (this.limits.containsKey(input.getType())) {
                keepAmount = (int)Math.min(keepAmount, this.budget(remaining, input.getType()));
                remaining.put(input.getType(), this.budget(remaining, input.getType()) - keepAmount);
            }

            List<ItemStack> overflow = new ArrayList<>();
            if (keepAmount < input.getAmount()) {
                overflow.add(withAmount(input, input.getAmount() - keepAmount));
            }

            if (keepAmount == 0) {
                return new CarryPolicy.TrimResult(null, overflow);
            }

            ItemStack kept = withAmount(input, keepAmount);
            if (!nonemptyContainer) {
                return new CarryPolicy.TrimResult(kept, overflow);
            }

            List<ItemStack> contents = new ArrayList<>(container.items().size());
            boolean changed = false;

            for (ItemStack child : container.items()) {
                CarryPolicy.TrimResult trimmed = this.trimInternal(child, remaining, depth + 1);
                contents.add(trimmed.kept());
                overflow.addAll(trimmed.overflow());
                changed |= !Objects.equals(child, trimmed.kept());
            }

            if (changed) {
                if (container.meta() instanceof BundleMeta bundle) {
                    bundle.setItems(contents.stream().filter(item -> !empty(item)).toList());
                    kept.setItemMeta(bundle);
                } else if (container.meta() instanceof BlockStateMeta blockMeta) {
                    ShulkerBox shulker = container.shulker();
                    shulker.getInventory().setContents(contents.toArray(ItemStack[]::new));
                    blockMeta.setBlockState(shulker);
                    kept.setItemMeta(blockMeta);
                }
            }

            return new CarryPolicy.TrimResult(kept, overflow);
        }
    }

    private CarryPolicy.Counted countInternal(ItemStack item, int depth) {
        EnumMap<Material, Long> result = new EnumMap<>(Material.class);
        if (!empty(item) && !this.limits.isEmpty()) {
            if (this.limits.containsKey(item.getType())) {
                result.put(item.getType(), (long)item.getAmount());
            }

            CarryPolicy.ContainerContents container;
            try {
                container = this.containerContents(item);
            } catch (RuntimeException unreadableMetadata) {
                return this.unknown();
            }

            if (container != null && container.hasContents()) {
                if (depth >= 16) {
                    return this.unknown();
                }

                for (ItemStack child : container.items()) {
                    CarryPolicy.Counted nested = this.countInternal(child, depth + 1);
                    if (!nested.complete()) {
                        return this.unknown();
                    }

                    merge(result, nested.counts(), item.getAmount());
                }

                return new CarryPolicy.Counted(result, true);
            } else {
                return new CarryPolicy.Counted(result, true);
            }
        } else {
            return new CarryPolicy.Counted(result, true);
        }
    }

    private CarryPolicy.ContainerContents containerContents(ItemStack var1) {
        if (isShulker(var1.getType())) {
            return null;
        } else if (this.countContainers && var1.hasItemMeta()) {
            ItemMeta var2 = var1.getItemMeta();
            return var2 instanceof BundleMeta var3 ? new CarryPolicy.ContainerContents(var2, var3.getItems(), null) : null;
        } else {
            return null;
        }
    }

    private int fittingAmount(int maximum, Map<Material, Long> perUnit, Map<Material, Long> remaining) {
        long amount = maximum;

        for (Entry<Material, Long> entry : perUnit.entrySet()) {
            if (entry.getValue() > 0L) {
                amount = Math.min(amount, this.budget(remaining, entry.getKey()) / entry.getValue());
            }
        }

        return (int)amount;
    }

    private long budget(Map<Material, Long> remaining, Material material) {
        int maximum = this.limits.get(material);
        return Math.max(0L, Math.min(maximum, remaining.getOrDefault(material, (long)maximum)));
    }

    private CarryPolicy.Counted unknown() {
        EnumMap<Material, Long> unknown = new EnumMap<>(Material.class);
        this.limits.keySet().forEach(material -> unknown.put(material, Long.MAX_VALUE));
        return new CarryPolicy.Counted(unknown, false);
    }

    private static void merge(Map<Material, Long> target, Map<Material, Long> source, long multiplier) {
        source.forEach(
            (material, amount) -> target.merge(material, saturatedMultiply(amount, multiplier), CarryPolicy::saturatedAdd)
        );
    }

    private static long saturatedMultiply(long first, long second) {
        return first != 0L && second != 0L ? (first > Long.MAX_VALUE / second ? Long.MAX_VALUE : first * second) : 0L;
    }

    private static long saturatedAdd(long first, long second) {
        return first > Long.MAX_VALUE - second ? Long.MAX_VALUE : first + second;
    }

    private static boolean empty(ItemStack item) {
        return item == null || item.getAmount() <= 0 || item.getType().isAir();
    }

    private static boolean isShulker(Material material) {
        return material == Material.SHULKER_BOX || material.name().endsWith("_SHULKER_BOX");
    }

    private static ItemStack withAmount(ItemStack input, int amount) {
        ItemStack clone = input.clone();
        clone.setAmount(amount);
        return clone;
    }

    private static CarryPolicy.TrimResult overflowOnly(ItemStack item) {
        return new CarryPolicy.TrimResult(null, List.of(item.clone()));
    }

    private record ContainerContents(ItemMeta meta, List<ItemStack> items, ShulkerBox shulker) {
        boolean hasContents() {
            return this.items.stream().anyMatch(item -> !CarryPolicy.empty(item));
        }
    }

    private record Counted(EnumMap<Material, Long> counts, boolean complete) {
    }

    public record TrimResult(ItemStack kept, List<ItemStack> overflow) {
        public TrimResult {
            overflow = List.copyOf(overflow);
        }
    }
}
