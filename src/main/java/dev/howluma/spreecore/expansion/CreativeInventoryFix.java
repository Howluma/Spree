package dev.howluma.spreecore.expansion;

/** Creative players must not be subjected to Spree's carried-item limits.
 * Creative clicks may represent client-side item cloning and the inventory
 * controller's normalization/cancel flow can otherwise discard moved stacks.
 * This does NOT disable legendary storage protection in actual containers. */
public final class CreativeInventoryFix {
  private CreativeInventoryFix() {}
  public static boolean isCreative(Object player){
    if(player==null)return false;
    try {return "CREATIVE".equals(String.valueOf(PublicBukkitMethods.call(player,"getGameMode")));}
    catch(Throwable ignored){return false;}
  }
  public static boolean bypass(boolean granted,Object player){
    return granted || isCreative(player);
  }
  /** Skip the old inventory normalizer before it clones/mutates creative items. */
  public static boolean isCreativeEvent(Object event){
    if(event==null)return false;
    Object player=null;
    try{player=PublicBukkitMethods.call(event,"getWhoClicked");}
    catch(Throwable ignored){try{player=PublicBukkitMethods.call(event,"getPlayer");}
      catch(Throwable ignoredAgain){return false;}}
    return isCreative(player);
  }
}
