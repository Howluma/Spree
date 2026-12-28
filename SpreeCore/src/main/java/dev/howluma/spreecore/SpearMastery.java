package dev.howluma.spreecore;

final class SpearMastery {
    static final String ID = "spear_mastery";
    static final String OLD = "concussion";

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
                if (var4 && !Season3.has(var2, "spear_mastery")) {
                    double var5 = SeasonTalentBalance.d("spear_mastery.cap", 2.0, 0.0);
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

    static String migrateId(String var0) {
        return "concussion".equals(var0) ? "spear_mastery" : var0;
    }

    static SeasonProgress.State migrate(SeasonProgress.State var0) {
        var0.majors.replaceAll((var0x, var1) -> migrateId(var1));
        var0.perks.replaceAll((var0x, var1) -> migrateId(var1));
        var0.offers.replaceAll((var0x, var1) -> var1.stream().map(SpearMastery::migrateId).distinct().toList());
        if (var0.inherited.remove("concussion")) {
            var0.inherited.add("spear_mastery");
        }

        var0.cooldowns.remove("concussion");
        return var0;
    }

    static void migrateSettings() {
        SeasonProgress.DISABLED.remove("concussion");
        SeasonProgress.WEIGHTS.remove("concussion");
        SeasonProgress.COOLDOWNS.remove("concussion");
    }
}
