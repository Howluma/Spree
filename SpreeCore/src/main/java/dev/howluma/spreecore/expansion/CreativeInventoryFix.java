package dev.howluma.spreecore.expansion;

public final class CreativeInventoryFix {
    private CreativeInventoryFix() {
    }

    private static Object get(Object var0, String var1) {
        if (var0 == null) {
            return null;
        }

        try {
            return PublicBukkitMethods.call(var0, var1);
        } catch (Exception var3) {
            return null;
        }
    }

    public static boolean isCreative(Object var0) {
        return "CREATIVE".equals(String.valueOf(get(var0, "getGameMode")));
    }

    public static boolean bypass(boolean var0, Object var1) {
        return var0 || isCreative(var1);
    }

    public static boolean isCreativeEvent(Object var0) {
        Object var1 = get(var0, "getWhoClicked");
        if (var1 == null) {
            var1 = get(var0, "getPlayer");
        }

        if (var1 == null) {
            var1 = get(var0, "getEntity");
        }

        return isCreative(var1);
    }

    public static boolean isPersonalCreativeView(Object var0) {
        if (!isCreativeEvent(var0)) {
            return false;
        }

        Object var1 = get(var0, "getView");
        Object var2 = get(var1, "getTopInventory");
        String var3 = String.valueOf(get(var2, "getType"));
        return "CREATIVE".equals(var3) || "PLAYER".equals(var3) || "CRAFTING".equals(var3);
    }
}
