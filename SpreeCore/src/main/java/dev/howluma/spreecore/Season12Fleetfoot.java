package dev.howluma.spreecore;

public final class Season12Fleetfoot {
    private Season12Fleetfoot() {
    }

    public static void refresh(Object var0) {
        if (Season3.has(var0, "fleetfoot")) {
            Object var1 = Season3.potionType("SPEED");
            Object var2 = Season3.call(var0, "getPotionEffect", var1);
            if (var2 != null) {
                int var3 = Season3.integer(Season3.call(var2, "getAmplifier"));
                int var4 = Season3.integer(Season3.call(var2, "getDuration"));
                if (var3 > 0 || var4 < 0 || var4 >= 40) {
                    return;
                }
            }

            Season3.addPotion(var0, "SPEED", 80, AbilityBalance.fleetLevel());
        }
    }
}
