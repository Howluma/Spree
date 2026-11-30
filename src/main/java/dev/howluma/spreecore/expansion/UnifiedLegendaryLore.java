package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * The single canonical lore catalog for all 12 Spree SMP legendary weapons.
 * Called by native creation, upgrade/migration and preview paths, and by
 * player/container refresh. Does not alter the weapon's combat data or PDC.
 * Uses Paper's legacy lore strings intentionally (same API as SpreeCore 2.0.8).
 */
public final class UnifiedLegendaryLore {
  private UnifiedLegendaryLore() {}
  private record Skill(String name, String[] detail, String unlockKey, String activationOverride, String cooldownKey, int defaultCooldown) {}
  private record Weapon(String id, String title, String tint, String kind, String base,
                        Skill[] abilities) {}
  private static final String DIV = "&8&m----------------------------";
  private static final String[] SLOTS={"Passive", "Offhand", "Passive", "Sneak + Offhand"};
  private static final int[] DEFAULT_UNLOCK={0,3,5,7};
  private static final Map<String,Weapon> CATALOG = new LinkedHashMap<>();
  private static final String ROOT="legendary.weapons.";
  private static Skill s(String name,String d1,String d2){return new Skill(name,new String[]{d1,d2},null,null,null,0);}
  private static Skill s(String name,String d1,String d2,String unlockKey){return new Skill(name,new String[]{d1,d2},unlockKey,null,null,0);}
  private static Skill act(String name,String d1,String d2,String role){return new Skill(name,new String[]{d1,d2},null,role,null,0);}
  private static Skill cd(Skill base,String key,int fallback){return new Skill(base.name,base.detail,base.unlockKey,base.activationOverride,key,fallback);}
  private static void add(String id,String title,String tint,String kind,String base,Skill... skills){
    if(skills.length!=4)throw new IllegalArgumentException("Exactly 4 skills per weapon: "+id);
    CATALOG.put(id,new Weapon(id,title,tint,kind,base,skills));
  }
  static {
    // Original abilities follow the shipped SpreeCore 2.0.8 legendary handlers.
    add("tundra","Tundra Tanto","&b","Dagger","Frost / control",
      cd(s("Frostbite","Hits can slow opponents.","Chill builds pressure during melee."),"frostbite-cooldown-seconds",10),
      cd(s("Ice Lock","Prime a strike to freeze the target.","Frozen targets cannot move briefly.","freeze-unlock"),"cooldown-seconds",40),
      s("Shatterpoint","Deal bonus damage against slowed foes.","Rewards applying frost first.","shatterpoint-unlock"),
      cd(s("Glacial Rift","Create a chilling path ahead.","Slows opponents within the rift.","glacial-rift-unlock"),"glacial-rift-cooldown-seconds",65));
    add("butcherer","Blood Butcher","&c","Axe","Bleeding / lifesteal",
      cd(s("Bleeding","Melee hits can inflict bleeding.","Bleeding damages over time."),"bleed-proc-cooldown-seconds",10),
      cd(s("Blood Rush","Sacrifice health for Strength III.","Temporary offensive power.","blood-rush-unlock"),"blood-rush-cooldown-seconds",50),
      s("Bloodthirst","Restore health from melee damage.","Rewards sustained offense.","bloodthirst-unlock"),
      cd(s("Crimson Cleave","Sweep an area ahead with a bloody arc.","Strike multiple nearby enemies.","crimson-cleave-unlock"),"crimson-cleave-cooldown-seconds",60));
    add("stormbreaker","Stormbreaker","&6","Axe","Lightning / area pressure",
      cd(s("Static Momentum","Movement charges the next attack.","Release stored energy on impact."),"static-momentum-cooldown-seconds",4),
      cd(s("Thunderclap","Release a powerful shockwave.","Damages and launches nearby foes.","thunderclap-unlock"),"thunderclap-cooldown-seconds",35),
      cd(s("Stormbrand","Attacks mark enemies with lightning.","Marks discharge after a delay.","stormbrand-unlock"),"stormbrand-per-target-cooldown-seconds",7),
      cd(s("Tempest","Summon a storm over the battlefield.","Lightning strikes nearby enemies.","tempest-unlock"),"tempest-cooldown-seconds",75));
    add("aquafier","Aquifer","&3","Blade","Water / momentum",
      s("Hydrokinetic","Movement speed increases melee damage.","Faster movement gives more power."),
      cd(s("Riptide","Dash toward your aim direction.","Hit nearby enemies along the dash.","riptide-unlock"),"riptide-cooldown-seconds",15),
      s("Slipstream","Gain a second dash during cooldown.","Press Offhand to trigger it.","slipstream-unlock"),
      cd(s("Maelstrom","Pull entities into a water vortex.","Absorb water, then release a burst.","maelstrom-unlock"),"maelstrom-cooldown-seconds",45));
    add("darkheart","Darkheart","&5","Scythe","Sweeping / soul binding",
      s("Dark Attraction","Sweep a wide frontal arc at full power.","Nearby enemies are pulled inward."),
      cd(s("Soulbound","Bind a nearby target for 6 seconds.","Pull them back if they leave the radius."),null,35),
      s("Unrestrained","Airborne attacks can sweep freely.","Keep normal primary critical strikes."),
      cd(s("Abyssal Exchange","Swap with a visible nearby opponent.","A brief cast warns of the exchange."),null,60));
    add("hailstorm","Hailstorm","&b","Ice Blaster","Rapid ranged ice attacks",
      cd(act("Icebreaker","Fire seven rapid ice bullets.","Each bullet deals true damage.","Right Click"),null,10),
      cd(s("Cold Frenzy","Accelerate firing and reload speed.","Unleash a brief icy barrage."),null,90),
      s("Ricochet","Ice projectiles rebound off blocks once.","Bank shots around cover."),
      cd(s("Glacial Rail","Fire a piercing rail of ice.","Heavy true damage along its path."),null,45));
    add("bloodsbane","Blood's Bane","&d","Sword","Combos / blood echoes",
      s("Bloodlust","Consecutive hits build combo damage.","Combos reset when you disengage."),
      cd(s("Crimson Thread","Mark a target and dash toward them.","Terrain stops the dash.","crimson-thread-unlock"),"crimson-thread-cooldown-seconds",45),
      s("Relentless","Sustain a combo for a movement boost.","Keep attacking to retain momentum.","relentless-unlock"),
      cd(s("Bloodstorm","Summon echoes of recent combat.","Echoes repeat a share of your damage.","bloodstorm-unlock"),"bloodstorm-cooldown-seconds",75));
    // New legendaries agreed in the 2.1.x expansion discussions.
    add("deadpoint","Deadpoint","&3","Spear","8 damage  /  1.0 speed",
      cd(s("Vanguard","Lunge III, once every 10 seconds.","Normal jab and charge remain usable."),null,10),
      cd(s("Riposte","Block 50% of an incoming attack.","Next jab (5s) sends a pushing phantom thrust."),null,22),
      s("Sweet Spot","Maximum-range jabs gain bonus damage.","Accurate jabs shorten Lunge cooldown."),
      cd(s("Breakneck","Dash with a prepared spear charge.","Maximum 7 actual hearts per charge."),null,45));
    add("faultline","Faultline","&b","Mace","Density II  /  4-heart hit cap",
      s("Unrelenting Impact","No special mace cooldown between smashes.","Direct hits cap at 4 actual hearts."),
      cd(s("Upheaval","Launch enemies and yourself upward.","Prepare an immediate aerial smash."),null,22),
      s("Second Wind","Gain Wind Burst I for chained smashes.","Reposition after successful impacts."),
      cd(s("Earthsplitter","Send three widening seismic waves.","Launch enemies without breaking terrain."),null,60));
    add("parallax","Parallax","&6","Bow","No ammo  /  10s firing cooldown",
      cd(s("Bankshot","Fully charged hits deal about 3 hearts.","Arrows can bounce off terrain once."),null,10),
      cd(s("Arcshift","Redirect one arrow while airborne.","Re-aim manually; no target homing."),null,20),
      s("Deadeye","Ricochets and redirects hit harder.","Successful trickshots reduce cooldown."),
      cd(s("Crossfire","Summon two spectral archers at your sides.","Merged beam chains between nearby foes."),null,60));
    add("crescendo","Crescendo","&e","Staff","Sharpness IV netherite equivalent",
      s("Spellweave","Every third melee hit sends a slash.","Slash travels five blocks forward."),
      cd(s("Runebreak","Release a piercing magical crescent.","Aimed spell, no prior charges needed."),null,16),
      cd(s("Harmonic Guard","Two quick hits create a short barrier.","Absorbs up to 1.5 hearts of damage."),null,20),
      cd(s("Grand Finale","Summon three separately aimed blades.","Their combined hit damage is capped."),null,55));
    add("flicker","Flicker","&a","Dagger","6 damage  /  2.0 speed",
      cd(s("Blindside","Strike from a side or rear angle.","Flanking hits receive bonus damage."),null,5),
      cd(s("Feintstep","Dash four blocks along your movement.","Leave a short-lived spectral decoy."),null,18),
      cd(s("Quickdraw","Switch from a different weapon to prime.","Next dagger hit partially bypasses armor."),null,10),
      cd(s("Blade Waltz","Empower three rapid dagger strikes.","Escalating slashes and attack speed."),null,50));
  }
  public static Set<String> ids(){return Collections.unmodifiableSet(CATALOG.keySet());}
  public static String idOf(Object type){
    if(type==null)return "";
    if(type instanceof String s)return canonicalId(s);
    try {Field f=type.getClass().getField("id");return canonicalId(String.valueOf(f.get(type)));}
    catch(Throwable ignored){return canonicalId(String.valueOf(type));}
  }
  public static String canonicalId(String raw){
    if(raw==null)return "";
    String id=raw.toLowerCase(Locale.ROOT).replace("_","").replace("-","").replace("'","").replace(" ","");
    if("bloodbutcher".equals(id)||"bloodbutcherer".equals(id))return "butcherer";
    if("aquifer".equals(id))return "aquafier";
    if("bloodsbane".equals(id))return "bloodsbane";
    return id;
  }
  private static String color(String s){return s.replace('&','\u00a7');}
  private static String plainColor(String s){return s.replaceAll("(?i)\u00a7[0-9a-fk-or]","");}
  private static String tabulate(String s){return color(s);}
  private static int unlock(Weapon weapon,int slot,Object plugin){
    if(slot==0)return 0;
    String suffix=weapon.abilities[slot].unlockKey;
    if(suffix==null)return DEFAULT_UNLOCK[slot];
    try {
      Object cfg=config(plugin);
      Object result=invoke(cfg,"getInt",ROOT+weapon.id+"."+suffix,DEFAULT_UNLOCK[slot]);
      if(result instanceof Number n)return Math.max(0,n.intValue());
    } catch(Throwable ignored){}
    return DEFAULT_UNLOCK[slot];
  }
  private static Object config(Object candidate){
    Object found=invokeQuiet(candidate,"getConfig");
    if(found!=null)return found;
    if(candidate!=null){
      try {Field f=candidate.getClass().getDeclaredField("plugin");f.setAccessible(true);found=invokeQuiet(f.get(candidate),"getConfig");if(found!=null)return found;}
      catch(Throwable ignored){}
    }
    return null;
  }
  private static int cooldown(Weapon w,Skill skill,Object plugin){
    if(skill.defaultCooldown<=0)return 0;
    if(skill.cooldownKey==null)return skill.defaultCooldown;
    try{
      Object cfg=config(plugin);
      Object result=invoke(cfg,"getDouble",ROOT+w.id+"."+skill.cooldownKey,(double)skill.defaultCooldown);
      if(result instanceof Number n)return Math.max(0,(int)Math.round(n.doubleValue()));
    }catch(Throwable ignored){}
    return skill.defaultCooldown;
  }
  /** Deterministic single output path, used by every producer and the item migrator. */
  public static List<String> render(Object type,int spree,boolean test,Object plugin){
    Weapon weapon=CATALOG.get(idOf(type));if(weapon==null)return null;
    int level=Math.max(0,spree);
    List<String> out=new ArrayList<>(30);
    out.add(tabulate("&8&lLEGENDARY &8| "+weapon.tint+"&l"+weapon.title));
    out.add(tabulate("&8"+weapon.kind+" &8| &7"+weapon.base));
    out.add(tabulate(DIV));
    for(int i=0;i<4;i++){
      Skill skill=weapon.abilities[i];int at=unlock(weapon,i,plugin);boolean open=test || level>=at;
      out.add("");
      String icon=open?"&a+":"&c-";
      out.add(tabulate(icon+" &8| "+(open?weapon.tint:"&8")+"&l"+skill.name.toUpperCase(Locale.ROOT)
          +" &8| "+(open?"&f":"&8")+(skill.activationOverride==null?SLOTS[i]:skill.activationOverride)+" &8["+at+"]"));
      for(String line:skill.detail)out.add(tabulate((open?"&7":"&8")+line));
      int seconds=cooldown(weapon,skill,plugin);
      if(seconds>0)out.add(tabulate("&8Cooldown: "+(open?"&f":"&8")+seconds+"s"));
      if(!open)out.add(tabulate("&8Requires &fSpree "+at));
    }
    out.add("");out.add(tabulate(DIV));
    if(test)out.add(tabulate("&b&lTEST COPY &8| &7All abilities unlocked"));
    else out.add(tabulate("&8Unlock progress &8| &7Current spree: &f"+level));
    return Collections.unmodifiableList(out);
  }
  public static List<String> renderOrOriginal(List<String> original,Object type,int spree,boolean test,Object plugin){
    List<String> unified=render(type,spree,test,plugin);return unified==null?original:unified;
  }
  /** Used for raw legacy lore paths whose signature has no type. Returns unmodified if unknown. */
  public static List<String> fromLegacy(List<String> old){
    if(old==null)return null;
    String header="";
    for(String line:old){if(line!=null && line.toUpperCase(Locale.ROOT).contains("LEGENDARY")){header=plainColor(line).toLowerCase(Locale.ROOT);break;}}
    for(Weapon w:CATALOG.values())if(header.contains(w.title.toLowerCase(Locale.ROOT)))return render(w.id,0,false,null);
    return old;
  }
  /** Applies lore to an authenticated SpreeCore relic without modifying enchants, stats or item ID. */
  public static boolean refreshItem(Object stack,int streak,Object plugin){
    if(stack==null)return false;
    try {
      Object meta=invoke(stack,"getItemMeta");if(meta==null)return false;
      Object pdc=invoke(meta,"getPersistentDataContainer");if(pdc==null)return false;
      Object stringType=Class.forName("org.bukkit.persistence.PersistentDataType").getField("STRING").get(null);
      String id=String.valueOf(invoke(pdc,"get",namespacedKey("spreecore","relic",plugin),stringType));
      if(!CATALOG.containsKey(canonicalId(id)))return false;
      Object byteType=Class.forName("org.bukkit.persistence.PersistentDataType").getField("BYTE").get(null);
      Object flag=invokeQuiet(pdc,"get",namespacedKey("spreecore","test_copy",plugin),byteType);
      boolean test=flag instanceof Number && ((Number)flag).intValue()!=0;
      List<String> expected=render(id,streak,test,plugin);
      Object old=invokeQuiet(meta,"getLore");
      if(expected.equals(old))return false;
      invoke(meta,"setLore",expected);
      invoke(stack,"setItemMeta",meta);
      return true;
    }catch(Throwable ignored){return false;}
  }
  /** Inventory refresh for existing items, carried ender chests, and open GUIs/containers. */
  public static int refreshPlayer(Object player,Object plugin,boolean includeOpen){
    if(player==null)return 0;
    int streak=0;
    try {Object manager=invokeQuiet(plugin,"streaks");Object n=invokeQuiet(manager,"streak",player);
      if(n instanceof Number val)streak=val.intValue();}catch(Throwable ignored){}
    int changed=0;
    Object inv=invokeQuiet(player,"getInventory");
    changed+=refreshInventory(inv,streak,plugin);
    Object ender=invokeQuiet(player,"getEnderChest");
    if(ender!=null)changed+=refreshInventory(ender,streak,plugin);
    if(includeOpen){
      Object view=invokeQuiet(player,"getOpenInventory");
      Object top=invokeQuiet(view,"getTopInventory");
      if(top!=inv && top!=ender)changed+=refreshInventory(top,streak,plugin);
      Object cursor=invokeQuiet(view,"getCursor");
      boolean cursorChanged=refreshItem(cursor,streak,plugin);
      if(cursorChanged){changed++;if(view!=null)invokeQuiet(view,"setCursor",cursor);}
    }
    return changed;
  }
  private static int refreshInventory(Object inv,int streak,Object plugin){
    if(inv==null)return 0;
    Object content=invokeQuiet(inv,"getContents");if(!(content instanceof Object[] items))return 0;
    int changed=0;
    for(int i=0;i<items.length;i++)if(refreshItem(items[i],streak,plugin)){
      try{invoke(inv,"setItem",i,items[i]);changed++;}catch(Throwable ignored){}
    }
    return changed;
  }
  private static Object namespacedKey(String namespace,String value,Object plugin)throws Exception{
    Class<?> cls=Class.forName("org.bukkit.NamespacedKey");
    for(Constructor<?> ctor:cls.getConstructors()){
      Class<?>[] params=ctor.getParameterTypes();if(params.length!=2)continue;
      if(params[0]==String.class && params[1]==String.class)return ctor.newInstance(namespace,value);
      if(plugin!=null&&params[0].isInstance(plugin)&&params[1]==String.class && namespace.equals("spreecore"))return ctor.newInstance(plugin,value);
    }
    throw new IllegalStateException("No NamespacedKey constructor");
  }
  private static Object invokeQuiet(Object object,String name,Object... args){
    try{return invoke(object,name,args);}catch(Throwable ignored){return null;}
  }
  private static Object invoke(Object object,String name,Object... args)throws Exception{
    if(object==null)throw new IllegalArgumentException("null target: "+name);
    for(Method m:object.getClass().getMethods()){
      if(!m.getName().equals(name)||m.getParameterCount()!=args.length)continue;
      Class<?>[] params=m.getParameterTypes();boolean valid=true;
      for(int i=0;i<params.length;i++){
        if(args[i]==null){if(params[i].isPrimitive()){valid=false;break;}continue;}
        Class<?> p=params[i];if(p.isPrimitive())p=switch(p.getName()){
          case "boolean"->Boolean.class;case "byte"->Byte.class;case "short"->Short.class;
          case "int"->Integer.class;case "long"->Long.class;case "double"->Double.class;
          case "float"->Float.class;default->p;};
        if(!p.isInstance(args[i])){valid=false;break;}
      }
      if(valid){try{return m.invoke(object,args);}catch(InvocationTargetException e){
        if(e.getCause() instanceof Exception ex)throw ex;throw new RuntimeException(e.getCause());}}
    }
    throw new NoSuchMethodException(object.getClass().getName()+"."+name);
  }
}