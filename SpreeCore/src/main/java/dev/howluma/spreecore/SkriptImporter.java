package dev.howluma.spreecore;


public final class SkriptImporter {
    private SkriptImporter() {
    }

    public record Result(int imported, int skipped, int errors, String detail) {
        public String summary() {
            return this.detail != null
                ? "&c" + this.detail
                : "&aImported " + this.imported + " Skript stats, skipped " + this.skipped + ", malformed " + this.errors + ".";
        }
    }
}
