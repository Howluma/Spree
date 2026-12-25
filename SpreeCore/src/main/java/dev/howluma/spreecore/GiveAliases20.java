package dev.howluma.spreecore;

final class GiveAliases20 {
    static String canonical(String var0) {
        return switch (var0) {
            case "crafted_spree", "crafted-spree", "craftedspree" -> "crafted";
            case "fate_sigil", "fate-sigil", "fatesigil" -> "sigil";
            default -> var0;
        };
    }
}
