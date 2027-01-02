package dev.howluma.spreecore;

import java.util.Objects;
import java.util.Map.Entry;

final class MenuFeedback {
    private static boolean enabled(String var0) {
        Object var1 = Season3.call(Season3.plugin, "getConfig");
        return Season3.yes(Season3.call(var1, "getBoolean", "talents.feedback.enabled", true))
            && Season3.yes(Season3.call(var1, "getBoolean", "talents.feedback." + var0, true));
    }

    private static void sound(Object var0, String var1, float var2, float var3) {
        if (enabled("sounds")) {
            Season3.call(var0, "playSound", Season3.call(var0, "getLocation"), "minecraft:" + var1, var2, var3);
        }
    }

    static void click(Object var0) {
        Season3.guard("menu click sound", () -> sound(var0, "ui.button.click", 0.32F, 1.25F));
    }

    static void claim(Object var0, String var1) {
        Season3.guard("reward feedback", () -> {
            SeasonProgress.Option var2 = SeasonProgress.OPTIONS.get(var1);
            if (var2 != null) {
                reward(var0, var2.kind());
            }
        });
    }

    static void practiceClaim(Object var0, String var1, String var2) {
        if (!Objects.equals(var1, var2)) {
            claim(var0, var1);
        }
    }

    static void batch(Object var0, SeasonProgress.State var1, SeasonProgress.State var2) {
        Season3.guard("randomized build feedback", () -> {
            String var3 = null;
            int var4 = 0;

            for (Entry var6 : var2.majors.entrySet()) {
                if (!Objects.equals(var1.majors.get(var6.getKey()), var6.getValue())) {
                    SeasonProgress.Option var7 = SeasonProgress.OPTIONS.get(var6.getValue());
                    if (var7 != null) {
                        var3 = var7.kind();
                        var4++;
                    }
                }
            }

            if (var4 > 0) {
                reward(var0, var4 == 1 ? var3 : "M");
            } else if (!var1.perks.equals(var2.perks)) {
                reward(var0, "P");
            }
        });
    }

    private static void reward(Object var0, String var1) {
        try (OwnParticles.Scope own = OwnParticles.by(var0)) {
            if ("P".equals(var1)) {
                sound(var0, "entity.experience_orb.pickup", 0.65F, 1.55F);
            } else {
                String var2 = switch (var1) {
                    case "I" -> "ENCHANT";
                    case "T" -> "ELECTRIC_SPARK";
                    case "V" -> "HAPPY_VILLAGER";
                    default -> "END_ROD";
                };
                sound(var0, "entity.player.levelup", 0.75F, 1.3F);
                if (enabled("particles")) {
                    Object var5 = Season3.call(Season3.call(var0, "getLocation"), "add", 0.0, 1.05, 0.0);
                    Object var6 = Season3.call(var0, "getWorld");
                    Season3.call(
                        var6, "spawnParticle", Season3.constant("org.bukkit.Particle", var2), var5, 22, 0.45, 0.6, 0.45, 0.045
                    );
                    Season3.call(
                        var6, "spawnParticle", Season3.constant("org.bukkit.Particle", "END_ROD"), var5, 9, 0.4, 0.55, 0.4, 0.025
                    );
                }
            }
        }
    }
}
