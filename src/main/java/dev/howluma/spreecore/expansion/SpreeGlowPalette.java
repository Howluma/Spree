package dev.howluma.spreecore.expansion;

/** Stable, high-contrast tiers for tab labels and Bukkit team outlines.
 * 10-14 is *always* vanilla yellow (&e), not gold or team-default white. */
public final class SpreeGlowPalette {
  private SpreeGlowPalette(){}
  public static String color(String original,int spree){
    if(spree<0)return "&c&l";
    if(spree>=30)return "&4&l";
    if(spree>=25)return "&d&l";
    if(spree>=20)return "&c&l";
    if(spree>=15)return "&6&l";
    if(spree>=10)return "&e&l";
    if(spree>=5)return "&a&l";
    return "&7&l";
  }
}
