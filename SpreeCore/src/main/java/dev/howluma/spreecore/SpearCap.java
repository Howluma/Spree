package dev.howluma.spreecore;

/** The damage cap of spears, for everyone. */
final class SpearCap {
    static final String CAP = "combat.spear.damage-cap-hearts";

    static void apply(Object var0) {
        Object var1 = Season3.maybe(var0, "getEntity");
        Object var2 = Season3.maybe(var0, "getDamager");
        if (Season3.player(var1)
            && Season3.player(var2)
            && SeasonMechanics.combatPlayer(var2)
            && !Season3.uuid(var1).equals(Season3.uuid(var2))
            && !Season3.yes(Season3.maybe(var0, "isCancelled"))
            && !CombatExtensions.bashAttack(var0)
            && !SeasonMechanics.indirect.containsKey(Season3.uuid(var2))) {
            String var3 = String.valueOf(Season3.maybe(var0, "getCause"));
            if (var3.equals("ENTITY_ATTACK") || var3.equals("ENTITY_SWEEP_ATTACK")) {
                boolean var4 = Season3.material(Season3.held(var2)).endsWith("_SPEAR")
                    || Season3.yes(Season3.maybe(var2, "hasActiveItem"))
                        && Season3.material(Season3.maybe(var2, "getActiveItem")).endsWith("_SPEAR");
                if (var4) {
                    double var5 = ((org.bukkit.configuration.file.FileConfiguration)Season3.config()).getDouble(CAP, 3.0) * 2.0;
                    if (Double.isFinite(var5) && var5 >= 0.0 && Season3.beforeAbs(var0) > var5) {
                        Season3.cap(var0, var5);
                    }
                }
            }
        }
    }

    static boolean ordinarySpear(Object var0, Object var1) {
        return Season3.material(var1).endsWith("_SPEAR")
            && Season3.maybe(Season3.call(Season3.plugin, "legendaries"), "type", var1) == null;
    }
}
