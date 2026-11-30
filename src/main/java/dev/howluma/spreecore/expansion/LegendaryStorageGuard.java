package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * A conservative, server-side guard for all authenticated Spree legendary items.
 * Cancels insertion, never deletes or duplicates items. Removing pre-existing
 * relics from containers is intentionally allowed so players can recover them.
 * Runs at HIGHEST priority through LegendaryExpansion's registered Bukkit listener.
 */
public final class LegendaryStorageGuard {
  private LegendaryStorageGuard() {}
  private static final Map<UUID,Long> lastNotice = new HashMap<>();
  private static final Set<String> DIRECT_STORAGE = Set.of(
      "SHELF", "CHISELED_BOOKSHELF", "DECORATED_POT", "LECTERN", "JUKEBOX",
      "FLOWER_POT", "CAMPFIRE", "SOUL_CAMPFIRE", "COMPOSTER");
  private static final Set<String> ENTITY_STORAGE = Set.of(
      "ITEM_FRAME", "GLOW_ITEM_FRAME", "ARMOR_STAND");
  private static final Set<String> WARNED = new HashSet<>();

  public static boolean isLegendaryItem(Object stack,Object plugin) {
    if(stack==null)return false;
    try {
      Object meta=quiet(stack,"getItemMeta");
      Object pdc=quiet(meta,"getPersistentDataContainer");
      if(pdc!=null){
        Object id=quiet(pdc,"get",key("spreecore","relic"),dataType("STRING"));
        if(id instanceof String text && UnifiedLegendaryLore.ids().contains(UnifiedLegendaryLore.canonicalId(text)))return true;
      }
      // Legacy, untagged ritual items can still be recognized by the native
      // LegendaryManager, rather than trusting just a custom display name.
      Object manager=quiet(plugin,"legendaries");
      return manager!=null && quiet(manager,"type",stack)!=null;
    }catch(Throwable err){warn(plugin,"recognition",err);return false;}
  }
  public static void handle(Object event,Object plugin){
    if(event==null || plugin==null)return;
    try {
      switch(event.getClass().getSimpleName()){
        case "InventoryClickEvent","InventoryCreativeEvent" -> onClick(event,plugin);
        case "InventoryDragEvent" -> onDrag(event,plugin);
        case "InventoryMoveItemEvent" -> onTransfer(event,plugin);
        case "InventoryPickupItemEvent" -> onHopperPickup(event,plugin);
        case "PlayerInteractEvent" -> onBlockInteract(event,plugin);
        case "PlayerInteractEntityEvent","PlayerInteractAtEntityEvent" -> onEntityInteract(event,plugin);
        case "PlayerArmorStandManipulateEvent" -> onArmorStand(event,plugin);
        case "EntityPickupItemEvent" -> onEntityPickup(event,plugin);
        default -> { }
      }
    }catch(Throwable err){warn(plugin,event.getClass().getSimpleName(),err);}
  }
  private static void onClick(Object e,Object plugin){
    Object view=quiet(e,"getView");
    Object top=quiet(view,"getTopInventory");
    Object who=quiet(e,"getWhoClicked");
    if(top==null || who==null)return;
    int topSize=number(quiet(top,"getSize"),0), raw=number(quiet(e,"getRawSlot"),-999);
    Object cursor=quiet(e,"getCursor"), current=quiet(e,"getCurrentItem");
    // Bundles are stored by right-clicking directly on an item in the PLAYER
    // inventory, without ever involving a non-player top inventory.
    if((isLegendaryItem(cursor,plugin) && isBundle(current)) ||
       (isLegendaryItem(current,plugin) && isBundle(cursor))){deny(e,who);return;}
    if(topSize<=0)return;
    if(raw>=0 && raw<topSize){
      // Placing/swapping cursor contents into a chest, shulker, anvil, hopper,
      // ender chest or plugin GUI. Extraction with an empty cursor is allowed.
      if(isLegendaryItem(cursor,plugin)){deny(e,who);return;}
      int hotbar=number(quiet(e,"getHotbarButton"),-1);
      if(hotbar>=0 && hotbar<=8){
        Object inv=quiet(who,"getInventory");
        if(isLegendaryItem(quiet(inv,"getItem",hotbar),plugin)){deny(e,who);return;}
      }
      Object click=quiet(e,"getClick");
      if(click!=null && "SWAP_OFFHAND".equals(String.valueOf(click))){
        Object inv=quiet(who,"getInventory");
        if(isLegendaryItem(quiet(inv,"getItemInOffHand"),plugin)){deny(e,who);return;}
      }
    }else if(raw>=topSize && !"CRAFTING".equals(String.valueOf(quiet(top,"getType")))
        && Boolean.TRUE.equals(quiet(e,"isShiftClick")) && isLegendaryItem(current,plugin)){
      // Shift-click routes to the other (top) inventory automatically.
      deny(e,who);
    }
  }
  private static void onDrag(Object e,Object plugin){
    if(!isLegendaryItem(quiet(e,"getOldCursor"),plugin))return;
    Object top=quiet(quiet(e,"getView"),"getTopInventory");
    int size=number(quiet(top,"getSize"),0);
    Object slots=quiet(e,"getRawSlots");
    if(size>0 && slots instanceof Iterable<?> iterable){
      for(Object slot:iterable)if(slot instanceof Number n && n.intValue()>=0 && n.intValue()<size){
        deny(e,quiet(e,"getWhoClicked"));return;
      }
    }
  }
  private static void onTransfer(Object e,Object plugin){
    if(isLegendaryItem(quiet(e,"getItem"),plugin))deny(e,null);
  }
  private static void onHopperPickup(Object e,Object plugin){
    Object entity=quiet(e,"getItem");
    if(isLegendaryItem(quiet(entity,"getItemStack"),plugin))deny(e,null);
  }
  private static void onBlockInteract(Object e,Object plugin){
    Object action=quiet(e,"getAction");
    if(action==null || !String.valueOf(action).startsWith("RIGHT_CLICK"))return;
    Object block=quiet(e,"getClickedBlock");
    Object material=quiet(block,"getType");
    if(material==null)return;
    String blockType=String.valueOf(material);
    boolean shelf="SHELF".equals(blockType)||blockType.endsWith("_SHELF");
    if(!DIRECT_STORAGE.contains(blockType) && !shelf)return;
    Object player=quiet(e,"getPlayer");
    if(isLegendaryItem(quiet(e,"getItem"),plugin)){deny(e,player);return;}
    // Powered shelves can swap 3/6/9 hotbar slots, including items the
    // player is NOT currently holding. Conservatively inspect all nine.
    if(shelf && Boolean.TRUE.equals(quiet(quiet(block,"getBlockData"),"isPowered"))){
      Object inv=quiet(player,"getInventory");
      for(int slot=0;slot<9;slot++)if(isLegendaryItem(quiet(inv,"getItem",slot),plugin))){
        deny(e,player);return;
      }
    }
  }
  private static void onEntityInteract(Object e,Object plugin){
    Object clicked=quiet(e,"getRightClicked");
    Object type=quiet(clicked,"getType");
    if(type==null || !ENTITY_STORAGE.contains(String.valueOf(type)))return;
    Object player=quiet(e,"getPlayer");
    Object inventory=quiet(player,"getInventory");
    Object hand=quiet(e,"getHand");
    Object held="OFF_HAND".equals(String.valueOf(hand)) ? quiet(inventory,"getItemInOffHand") : quiet(inventory,"getItemInMainHand");
    if(isLegendaryItem(held,plugin))deny(e,player);
  }
  private static void onArmorStand(Object e,Object plugin){
    if(isLegendaryItem(quiet(e,"getPlayerItem"),plugin))deny(e,quiet(e,"getPlayer"));
  }
  private static void onEntityPickup(Object e,Object plugin){
    Object entity=quiet(e,"getEntity");
    if(entity==null || "PLAYER".equals(String.valueOf(quiet(entity,"getType"))))return;
    if(isLegendaryItem(quiet(quiet(e,"getItem"),"getItemStack"),plugin))deny(e,null);
  }
  private static boolean isBundle(Object item){
    Object mat=quiet(item,"getType");
    return mat!=null && ("BUNDLE".equals(String.valueOf(mat)) || String.valueOf(mat).endsWith("_BUNDLE"));
  }
  private static void deny(Object event,Object player){
    quiet(event,"setCancelled",true);
    if(player==null)return;
    Object uid=quiet(player,"getUniqueId");
    if(!(uid instanceof UUID id))return;
    long now=System.currentTimeMillis();
    if(now-lastNotice.getOrDefault(id,0L)<1600L)return;
    lastNotice.put(id,now);
    quiet(player,"sendMessage","\u00a7cLegendary weapons cannot be stored in containers or displays.");
  }
  private static int number(Object n,int fallback){return n instanceof Number ? ((Number)n).intValue():fallback;}
  private static Object dataType(String name)throws Exception{
    return Class.forName("org.bukkit.persistence.PersistentDataType").getField(name).get(null);
  }
  private static Object key(String ns,String id)throws Exception{
    return Class.forName("org.bukkit.NamespacedKey").getConstructor(String.class,String.class).newInstance(ns,id);
  }
  private static Object quiet(Object o,String method,Object... args){
    try{return call(o,method,args);}catch(Throwable ignored){return null;}
  }
  private static Object call(Object o,String method,Object... args)throws Exception{
    if(o==null)throw new IllegalArgumentException("Null call: "+method);
    for(Method m:o.getClass().getMethods()){
      if(!m.getName().equals(method)||m.getParameterCount()!=args.length)continue;
      Class<?>[] params=m.getParameterTypes();boolean good=true;
      for(int i=0;i<args.length;i++){
        if(args[i]==null){if(params[i].isPrimitive()){good=false;break;}continue;}
        Class<?> p=params[i];
        if(p.isPrimitive())p=switch(p.getName()){
          case "int"->Integer.class;case "long"->Long.class;case "boolean"->Boolean.class;
          case "double"->Double.class;case "float"->Float.class;case "short"->Short.class;
          case "byte"->Byte.class;default->p;};
        if(!p.isInstance(args[i])){good=false;break;}
      }
      if(good){try{return m.invoke(o,args);}catch(InvocationTargetException cause){
        if(cause.getCause() instanceof Exception ex)throw ex;
        throw new RuntimeException(cause.getCause());}}
    }
    throw new NoSuchMethodException(o.getClass().getName()+"."+method);
  }
  private static void warn(Object plugin,String kind,Throwable t){
    if(!WARNED.add(kind))return;
    Object logger=quiet(plugin,"getLogger");
    if(logger instanceof Logger l)l.warning("[Spree Legendary Storage] "+kind+": "+t);
  }
}