package dev.howluma.spreecore;

final class Season22Consumption {
    private static final String MARK = "consumption22";

    private static Object key() {
        return SeasonMechanics.key("consumption22");
    }

    private static Object meta(Object var0) {
        return Season3.maybe(var0, "getItemMeta");
    }

    private static Object pdc(Object var0) {
        return Season3.maybe(var0, "getPersistentDataContainer");
    }

    private static Season22Consumption.Mark mark(Object var0) {
        return Season22Consumption.Mark.read(Season3.maybe(pdc(var0), "get", key(), SeasonMechanics.ptype("STRING")));
    }

    private static Object consumable(Object var0) {
        return SeasonMechanics.component(var0, "CONSUMABLE");
    }

    private static float seconds(Object var0) {
        return Season3.maybe(var0, "consumeSeconds") instanceof Number var2 ? var2.floatValue() : Float.NaN;
    }

    private static boolean close(float var0, float var1) {
        return Math.abs(var0 - var1) < 1.0E-4F;
    }

    private static Object withSeconds(Object var0, float var1) {
        Object var2 = Season3.call(var0, "toBuilder");
        Season3.call(var2, "consumeSeconds", var1);
        return Season3.call(var2, "build");
    }

    static boolean using(Object var0) {
        return Season3.yes(Season3.maybe(var0, "hasActiveItem"));
    }

    static float duration(float var0, int var1, boolean var2) {
        return Float.isFinite(var0) && !(var0 <= 0.05F)
            ? Math.max(
                0.05F,
                (float)(
                    var0
                        / (
                            1.0
                                + SeasonTalentBalance.d("consumption.percent", 0.01, 0.0) * Math.max(0, var1)
                                + (var2 ? SeasonTalentBalance.d("emergency_rations.speed", 0.01, 0.0) : 0.0)
                        )
                )
            )
            : var0;
    }

    static boolean normalize(Object var0) {
        if (var0 == null) {
            return false;
        }

        Object var1 = meta(var0);
        if (var1 == null) {
            return false;
        }

        Season22Consumption.Mark var2 = mark(var1);
        if (var2 == null) {
            return false;
        }

        Object var3 = consumable(var0);
        float var4 = seconds(var3);
        boolean var5 = var3 != null && close(var4, var2.applied);
        Object var6 = var5 ? withSeconds(var3, var2.base) : null;
        Object var7 = var5 && !var2.overridden
            ? Season3.maybe(Season3.maybe(var0, "getType"), "getDefaultData", SeasonMechanics.dc("CONSUMABLE"))
            : null;
        Season3.call(pdc(var1), "remove", key());
        Season3.call(var0, "setItemMeta", var1);
        if (var5) {
            if (!var2.overridden && var6.equals(var7)) {
                Season3.call(var0, "resetData", SeasonMechanics.dc("CONSUMABLE"));
            } else {
                Season3.call(var0, "setData", SeasonMechanics.dc("CONSUMABLE"), var6);
            }
        }

        return true;
    }

    static void refresh(Object var0) {
        boolean var1 = using(var0);
        String var2 = var1 ? Season3.str(Season3.maybe(var0, "getActiveItemHand")) : "";
        if (!var1 || var2.equals("HAND") || var2.equals("OFF_HAND")) {
            int var3 = Season3.copies(var0, "consumption");
            boolean var4 = Season3.num(Season3.maybe(var0, "getHealth"))
                    < SeasonTalentBalance.d("emergency_rations.threshold", 2.0, 0.0)
                && Season3.ready(var0, "emergency_rations");
            Object var5 = SeasonMechanics.inventory(var0);

            for (String var9 : new String[]{"HAND", "OFF_HAND"}) {
                if (!var1 || !var9.equals(var2)) {
                    Object var10 = Season3.constant("org.bukkit.inventory.EquipmentSlot", var9);
                    Object var11 = Season3.call(var5, "getItem", var10);
                    Object var12 = consumable(var11);
                    if (var12 != null) {
                        Object var13 = meta(var11);
                        if (var13 != null) {
                            Season22Consumption.Mark var14 = mark(var13);
                            float var15 = seconds(var12);
                            if (Float.isFinite(var15)) {
                                if (var14 != null && !close(var15, var14.applied)) {
                                    Object var23 = SeasonMechanics.cloneOf(var11);
                                    if (normalize(var23)) {
                                        Season3.call(var5, "setItem", var10, var23);
                                    }
                                } else {
                                    float var16 = var14 == null ? var15 : var14.base;
                                    float var17 = duration(var16, var3, var4);
                                    if (close(var16, var17)) {
                                        if (var14 != null) {
                                            Object var18 = SeasonMechanics.cloneOf(var11);
                                            if (normalize(var18)) {
                                                Season3.call(var5, "setItem", var10, var18);
                                            }
                                        }
                                    } else if (var14 == null || !close(var15, var17) || var14.emergency != var4) {
                                        boolean var24 = var14 != null
                                            ? var14.overridden
                                            : Season3.yes(
                                                Season3.call(var11, "isDataOverridden", SeasonMechanics.dc("CONSUMABLE"))
                                            );
                                        Object var19 = SeasonMechanics.cloneOf(var11);
                                        Object var20 = meta(var19);
                                        Season22Consumption.Mark var21 = new Season22Consumption.Mark(var16, var17, var24, var4);
                                        Object var22 = withSeconds(var12, var17);
                                        Season3.call(pdc(var20), "set", key(), SeasonMechanics.ptype("STRING"), var21.encoded());
                                        Season3.call(var19, "setItemMeta", var20);
                                        Season3.call(var19, "setData", SeasonMechanics.dc("CONSUMABLE"), var22);
                                        Season3.call(var5, "setItem", var10, var19);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    static void start(Object var0, Object var1, boolean var2) {
        if (var2 && var1 != null) {
            Season22Consumption.Mark var3 = mark(meta(var1));
            if (var3 != null && var3.emergency && close(seconds(consumable(var1)), var3.applied)) {
                Season3.proc(var0, "emergency_rations", 35);
            }
        }
    }

    static boolean similar(Object var0, Object var1) {
        if (var0 != null && var1 != null) {
            if (Season3.yes(Season3.call(var0, "isSimilar", var1))) {
                return true;
            }

            Object var2 = SeasonMechanics.cloneOf(var0);
            Object var3 = SeasonMechanics.cloneOf(var1);
            boolean var4 = SeasonMechanics.normalize(var2);
            boolean var5 = SeasonMechanics.normalize(var3);
            return (var4 || var5) && Season3.yes(Season3.call(var2, "isSimilar", var3));
        } else {
            return false;
        }
    }

    private record Mark(float base, float applied, boolean overridden, boolean emergency) {
        String encoded() {
            return this.base + ":" + this.applied + ":" + (this.overridden ? 1 : 0) + ":" + (this.emergency ? 1 : 0);
        }

        static Season22Consumption.Mark read(Object var0) {
            if (var0 instanceof String var1) {
                try {
                    String[] var2 = var1.split(":", -1);
                    if (var2.length != 4) {
                        return null;
                    }

                    float var3 = Float.parseFloat(var2[0]);
                    float var4 = Float.parseFloat(var2[1]);
                    return Float.isFinite(var3) && Float.isFinite(var4) && !(var3 < 0.0F) && !(var4 < 0.0F)
                        ? new Season22Consumption.Mark(var3, var4, "1".equals(var2[2]), "1".equals(var2[3]))
                        : null;
                } catch (RuntimeException var5) {
                    return null;
                }
            } else {
                return null;
            }
        }
    }
}
