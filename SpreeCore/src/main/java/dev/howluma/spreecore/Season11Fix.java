package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.bukkit.craftbukkit.enchantments.CraftEnchantment;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class Season11Fix {
    private static final String OLD = "soft_landing";
    private static final String PERK = "explosive_power";
    private static final String OLD_SCALE = "quickdraw";
    private static final String SCALE = "scale";
    private static final Map<UUID, Season11Fix.Anchor> anchors = new HashMap<>();

    static Object call(Object var0, String var1, Object... var2) {
        return Season3.call(var0, var1, var2);
    }

    static Object maybe(Object var0, String var1, Object... var2) {
        return Season3.maybe(var0, var1, var2);
    }

    static boolean yes(Object var0) {
        return Season3.yes(var0);
    }

    static double n(Object var0) {
        return Season3.num(var0);
    }

    static Object loc(Object var0) {
        return SeasonMechanics.location(var0);
    }

    static Object vel(Object var0) {
        return SeasonMechanics.velocity(var0);
    }

    static double x(Object var0) {
        return SeasonMechanics.x(var0);
    }

    static double y(Object var0) {
        return SeasonMechanics.y(var0);
    }

    static double z(Object var0) {
        return SeasonMechanics.z(var0);
    }

    static Object v(double var0, double var2, double var4) {
        return SeasonMechanics.vector(var0, var2, var4);
    }

    static void setVel(Object var0, double var1, double var3, double var5) {
        call(var0, "setVelocity", v(var1, var3, var5));
    }

    static Object nativeField(Object var0, String var1) {
        try {
            Object var2 = call(var0, "getHandle");
            Field var3 = SeasonMechanics.findField(var2.getClass(), var1);
            var3.setAccessible(true);
            return var3.get(var2);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError var4) {
            return null;
        }
    }

    private static String newId(String var0) {
        return "soft_landing".equals(var0) ? "explosive_power" : ("quickdraw".equals(var0) ? "scale" : var0);
    }

    public static SeasonProgress.State migrate(SeasonProgress.State var0) {
        var0.perks.replaceAll((var0x, var1) -> newId(var1));
        if (var0.inherited.remove("soft_landing")) {
            var0.inherited.add("explosive_power");
        }

        if (var0.inherited.remove("quickdraw")) {
            var0.inherited.add("scale");
        }

        var0.offers.replaceAll((var0x, var1) -> var1.stream().map(var0xx -> newId(var0xx)).distinct().toList());
        return var0;
    }

    public static void migrateSettings() {
        for (String var1 : List.of("soft_landing", "quickdraw")) {
            String var2 = newId(var1);
            if (SeasonProgress.DISABLED.remove(var1)) {
                SeasonProgress.DISABLED.add(var2);
            }

            Integer var3 = SeasonProgress.WEIGHTS.remove(var1);
            if (var3 != null) {
                SeasonProgress.WEIGHTS.putIfAbsent(var2, var3);
            }
        }
    }

    private static boolean solid(Object var0) {
        return var0 != null && yes(maybe(maybe(var0, "getType"), "isSolid"));
    }

    static boolean solidAt(Object var0, double var1, double var3, double var5) {
        Object var7 = SeasonMechanics.cloneOf(var0);
        call(var7, "add", var1, var3, var5);
        return solid(maybe(var7, "getBlock"));
    }

    public static void projectileHit(Object var0) {
        Object var1 = maybe(var0, "getEntity");
        if ("FISHING_BOBBER".equals(SeasonMechanics.entityType(var1))
            || "FISHING_HOOK".equals(SeasonMechanics.entityType(var1))) {
            Object var2 = maybe(var0, "getHitBlock");
            if (solid(var2)) {
                anchors.put(Season3.uuid(var1), new Season11Fix.Anchor(var1, var2, loc(var1), SeasonMechanics.tick));
            }
        }
    }

    private static boolean anchored(Object var0, Season11Fix.Anchor var1) {
        if (var1 != null && solid(var1.block()) && SeasonMechanics.distance(loc(var0), var1.loc()) <= 0.9) {
            return true;
        }

        boolean var2 = yes(maybe(var0, "isOnGround"))
            || Boolean.TRUE.equals(nativeField(var0, "horizontalCollision"))
            || Boolean.TRUE.equals(nativeField(var0, "inGround"));
        if (!var2) {
            return false;
        }

        Object var3 = loc(var0);
        return solidAt(var3, 0.0, 0.0, 0.0)
            || solidAt(var3, 0.0, -0.35, 0.0)
            || solidAt(var3, 0.0, 0.35, 0.0)
            || solidAt(var3, 0.35, 0.0, 0.0)
            || solidAt(var3, -0.35, 0.0, 0.0)
            || solidAt(var3, 0.0, 0.0, 0.35)
            || solidAt(var3, 0.0, 0.0, -0.35);
    }

    public static void fish(Object var0) {
        CombatExtensions.grapple(var0);
        Object var1 = call(var0, "getPlayer");
        Object var2 = call(var0, "getHook");
        Object var3 = maybe(var0, "getCaught");
        String var4 = Season3.str(call(var0, "getState"));
        if (var2 != null && SeasonMechanics.combatPlayer(var1)) {
            UUID var5 = Season3.uuid(var2);
            if (var4.equals("FISHING")) {
                anchors.remove(var5);
            } else if (!var4.equals("BITE")) {
                Season11Fix.Anchor var6 = anchors.remove(var5);
                if (var4.equals("CAUGHT_ENTITY")
                    && Season3.player(var3)
                    && SeasonMechanics.enemy(var1, var3)
                    && Season3.proc(var1, "harpoon", 15)) {
                    Season3.next(() -> {
                        if (SeasonMechanics.valid(var1) && SeasonMechanics.valid(var3)) {
                            SeasonMechanics.trueDamage(var1, var3, SeasonTalentBalance.d("harpoon.damage", 2.0, 0.0));
                            TalentStatus.struck(var3, "HARPOONED", "Hit through your armor");
                        }
                    });
                }

                if (var4.equals("CAUGHT_ENTITY")
                    && SeasonMechanics.isTnt(var3)
                    && SeasonMechanics.valid(var3)
                    && !yes(maybe(var3, "isOnGround"))) {
                    if (Season3.has(var1, "__retired_airburst")
                        && yes(maybe(var1, "isSneaking"))
                        && n(maybe(var3, "getFuseTicks")) > SeasonTalentBalance.d("airburst.fuse", 20.0, 0.0)
                        && Season3.proc(var1, "__retired_airburst", 12)) {
                        call(var3, "setFuseTicks", SeasonTalentBalance.i("airburst.fuse", 20.0, 0.0));
                    }

                    Object var14 = SeasonMechanics.direction(loc(var2), loc(var1));
                    Object var15 = vel(var3);
                    double var16 = Season3.has(var1, "__retired_rebound") ? 0.025 : 0.0;
                    if (var16 > 0.0) {
                        setVel(var3, x(var15) + x(var14) * var16, y(var15) + y(var14) * var16, z(var15) + z(var14) * var16);
                    }

                    // The bobber pulls the TNT right after this event, and that is not a bounce.
                    RicochetTnt.pulled((org.bukkit.entity.TNTPrimed)var3, new org.bukkit.util.Vector(x(var14), y(var14), z(var14)).multiply(0.1));
                } else if (var3 == null && yes(maybe(var1, "isSneaking")) && Season3.has(var1, "__retired_grapple")) {
                    if (var4.equals("IN_GROUND") || var4.equals("REEL_IN") && anchored(var2, var6)) {
                        Object var7 = loc(var1);
                        Object var8 = loc(var2);
                        double var9 = SeasonMechanics.distance(var7, var8);
                        if (Double.isFinite(var9)
                            && !(var9 <= 1.0)
                            && !(var9 > SeasonTalentBalance.d("grapple.range", 1.0, 0.0))
                            && Season3.proc(var1, "__retired_grapple", 10)) {
                            Object var11 = SeasonMechanics.direction(var7, var8);
                            double var12 = Math.min(
                                    SeasonTalentBalance.d("grapple.speed", 1.0, 0.0),
                                    SeasonTalentBalance.d("grapple.base", 1.0, 0.0)
                                        + var9 * SeasonTalentBalance.d("grapple.acceleration", 1.0, 0.0)
                                )
                                / var9;
                            setVel(
                                var1,
                                x(var11) * var12,
                                Math.min(
                                    SeasonTalentBalance.d("grapple.vertical", 1.0, 0.0),
                                    y(var11) * var12 + SeasonTalentBalance.d("grapple.lift", 1.0, 0.0)
                                ),
                                z(var11) * var12
                            );
                        }
                    }
                }
            }
        }
    }

    private static boolean ordinarySpear(Object var0, Object var1) {
        return var1 != null
            && Season3.material(var1).endsWith("_SPEAR")
            && SpearCap.ordinarySpear(var0, var1);
    }

    private static long remaining(Object var0) {
        return Math.max(0L, Season3.state(var0).cooldowns.getOrDefault("lancer", 0L) - System.currentTimeMillis());
    }

    /** Runs a jab as if the held spear had this level of Lunge. 0 is no Lunge. The spear itself keeps its enchantments. */
    private static void jabWithLunge(Player player, int level, Runnable jab) {
        net.minecraft.world.item.ItemStack spear;
        ItemEnchantments before;
        try {
            spear = ((CraftPlayer)player).getHandle().getMainHandItem();
            before = spear.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            ItemEnchantments.Mutable during = new ItemEnchantments.Mutable(before);
            during.set(CraftEnchantment.bukkitToMinecraftHolder(Enchantment.LUNGE), level);
            spear.set(DataComponents.ENCHANTMENTS, during.toImmutable());
        } catch (RuntimeException | LinkageError error) {
            Season3.warn("Lunge on spears", error);
            Season3.msg(player, "Spears do not work right now. Tell an admin.");
            return;
        }

        try {
            jab.run();
        } finally {
            spear.set(DataComponents.ENCHANTMENTS, before);
        }
    }

    /** Lancer gives every ordinary spear Lunge, with a cooldown. Without it, or during the cooldown, no spear lunges. */
    public static Runnable wrapLunge(Runnable jab, Object holder) {
        return () -> {
            ItemStack spear = holder instanceof Player player ? player.getInventory().getItemInMainHand() : null;
            if (!(holder instanceof Player player) || !SeasonMechanics.combatPlayer(player) || !ordinarySpear(player, spear)) {
                jab.run();
            } else if (Season3.proc(player, "lancer", 15)) {
                jabWithLunge(player, Math.max(SeasonTalentBalance.i("lancer.level", 1.0, 0.0), spear.getEnchantmentLevel(Enchantment.LUNGE)), jab);
                SeasonMechanics.propulsion
                    .put(player.getUniqueId(), System.currentTimeMillis() + SeasonTalentBalance.j("momentum.window", 1000.0, 0.0));
                showCooldown(player, spear, remaining(player));
            } else if (spear.containsEnchantment(Enchantment.LUNGE)) {
                jabWithLunge(player, 0, jab);
            } else {
                jab.run();
            }
        };
    }

    private static void showCooldown(Object var0, Object var1, long var2) {
        int var4 = (int)Math.min(2147483647L, (var2 + 49L) / 50L);
        if (var4 > 0) {
            try {
                int var5 = (int)n(call(var0, "getCooldown", var1));
                if (var5 < var4 - 2 || var5 == 0) {
                    call(var0, "setCooldown", var1, var4);
                }
            } catch (RuntimeException | LinkageError var8) {
                Object var6 = maybe(var1, "getType");
                int var7 = (int)n(maybe(var0, "getCooldown", var6));
                if (var7 < var4 - 2 || var7 == 0) {
                    call(var0, "setCooldown", var6, var4);
                }
            }
        }
    }

    public static void tickPlayer(Object var0) {
        if (SeasonMechanics.combatPlayer(var0)) {
            long var1 = remaining(var0);
            if (var1 > 0L) {
                Object var3 = Season3.held(var0);
                if (ordinarySpear(var0, var3)) {
                    showCooldown(var0, var3, var1);
                }
            }
        }
    }

    public static void prune() {
        if (SeasonMechanics.tick % 40 == 0) {
            anchors.values().removeIf(var0 -> !SeasonMechanics.valid(var0.hook()) || SeasonMechanics.tick - var0.tick() > 1200);
        }
    }

    public static void shutdown() {
        anchors.clear();
    }

    public static String packetAnchor(Object var0) {
        if (maybe(var0, "get", "packet_handler") != null) {
            return "packet_handler";
        }

        Object var1 = call(var0, "names");
        if (var1 instanceof Iterable var2) {
            for (Object var4 : var2) {
                Object var5 = maybe(var0, "get", String.valueOf(var4));
                if (var5 != null) {
                    for (Class var6 = var5.getClass(); var6 != null; var6 = var6.getSuperclass()) {
                        if (var6.getName().equals("net.minecraft.network.Connection")) {
                            return String.valueOf(var4);
                        }
                    }
                }
            }
        }

        throw new IllegalStateException("No Minecraft connection handler in channel pipeline: " + var1);
    }

    private record Anchor(Object hook, Object block, Object loc, int tick) {
    }
}
