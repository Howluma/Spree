package dev.howluma.spreecore;

import java.util.Locale;

final class RawDamageDisplay {
    static String format(String var0, double var1, String var3) {
        return " hearts".equals(var3) && var0.toLowerCase(Locale.ROOT).contains("raw damage")
            ? SeasonTalentBalance.fmt(var1 * 2.0) + " damage"
            : SeasonTalentBalance.fmt(var1) + var3;
    }
}
