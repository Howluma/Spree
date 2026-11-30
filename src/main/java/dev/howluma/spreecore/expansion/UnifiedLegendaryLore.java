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
  // Precisely the same lore spacing, headings, order, and unlock status for
  // all twelve legendaries. Only weapon-specific color pairs vary.
  private record Tone(int bright,int dark) {}
  private static final Map<String,Tone> THEMES=Map.ofEntries(
    Map.entry("tundra",new Tone(0x93EAFF,0x276CA5)),
    Map.entry("butcherer",new Tone(0xF38B9C,0x94384F)),
    Map.entry("stormbreaker",new Tone(0xFFDA79,0xA4671F)),
    Map.entry("aquafier",new Tone(0x6AE7D8,0x266F91)),
    Map.entry("darkheart",new Tone(0xBC8DE9,0x593587)),
    Map.entry("hailstorm",new Tone(0x94F5F8,0x368CA6)),
    Map.entry("bloodsbane",new Tone(0xF48CA2,0x802848)),
    Map.entry("deadpoint",new Tone(0xF07469,0x682A39)),
    Map.entry("faultline",new Tone(0xE5A16A,0x6C3F31)),
    Map.entry("parallax",new Tone(0xF5D37F,0x87602C)),
    Map.entry("crescendo",new Tone(0xF5B9AA,0x966E64)),
    Map.entry("flicker",new Tone(0xB4EFCE,0x367458))
  );
  private static String hex(int value){
    StringBuilder s=new StringBuilder("§x");
    for(char c:String.format(Locale.ROOT,"%06x",value).toCharArray())s.append('§').append(c);
    return s.toString();
  }
  private static String tint(Weapon w,boolean bright){
    Tone t=THEMES.get(w.id);return hex(t==null?0xA8B3BE:(bright?t.bright:t.dark));
  }
  private static String gradient(Weapon w,String text){
    Tone tone=THEMES.get(w.id);if(tone==null)return "§7"+text;
    StringBuilder result=new StringBuilder();
    int total=Math.max(1,text.length()-1),index=0;
    for(char c:text.toCharArray()){
      double t=(double)index++/total;
      int a=tone.bright,b=tone.dark;
      int r=(int)Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
      int g=(int)Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
      int bl=(int)Math.round((a&255)*(1-t)+(b&255)*t);
      result.append(hex((r<<16)|(g<<8)|bl)).append(c);
    }
    return result.toString();
  }
  private static String divider(Weapon w){return gradient(w,"━━━━━━━━━━━━━━━━━━━━");}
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
      cd(s("Frostbite","Hits may slow movement and attack speed.","Debuff creates time for follow-up strikes."),"frostbite-cooldown-seconds",10),
      cd(s("Ice Lock","Prime your next hit to freeze an enemy.","Briefly prevents their movement.","freeze-unlock"),"cooldown-seconds",40),
      s("Shatterpoint","Deal bonus damage to slowed enemies.","Requires precise follow-up hits.","shatterpoint-unlock"),
      cd(s("Glacial Rift","Leave a freezing trail while moving.","Enemies inside it become chilled.","glacial-rift-unlock"),"glacial-rift-cooldown-seconds",65));
    add("butcherer","Blood Butcher","&c","Axe","Bleeding / lifesteal",
      cd(s("Bleeding","Melee hits can cause true-damage bleed.","Bleeding deals damage over time."),"bleed-proc-cooldown-seconds",10),
      cd(s("Blood Rush","Trade maximum health for Strength III.","Power fades when the buff expires.","blood-rush-unlock"),"blood-rush-cooldown-seconds",50),
      s("Bloodthirst","Recover health when dealing melee damage.","Healing rewards aggressive combat.","bloodthirst-unlock"),
      cd(s("Crimson Cleave","Release a damaging crimson cleave.","Catch multiple targets in its path.","crimson-cleave-unlock"),"crimson-cleave-cooldown-seconds",60));
    add("stormbreaker","Stormbreaker","&6","Axe","Lightning / area pressure",
      cd(s("Static Momentum","Sprinting charges your next melee blow.","Release the stored power on impact."),"static-momentum-cooldown-seconds",4),
      cd(s("Thunderclap","Release a heavy lightning shockwave.","Damages enemies around you.","thunderclap-unlock"),"thunderclap-cooldown-seconds",35),
      cd(s("Stormbrand","Charged hits mark an enemy.","Their retaliation triggers lightning.","stormbrand-unlock"),"stormbrand-per-target-cooldown-seconds",7),
      cd(s("Tempest","Summon a visible storm overhead.","Repeated lightning strikes hit enemies.","tempest-unlock"),"tempest-cooldown-seconds",75));
    add("aquafier","Aquifer","&3","Blade","Water / momentum",
      s("Hydrokinetic","Melee damage scales with your speed.","Keep moving to maximize each strike."),
      cd(s("Riptide","Dash quickly toward your crosshair.","Damage enemies along your path.","riptide-unlock"),"riptide-cooldown-seconds",15),
      s("Slipstream","Qualifying hits grant a bonus dash.","Use it while Riptide is recharging.","slipstream-unlock"),
      cd(s("Maelstrom","Gather nearby water into a vortex.","Pull enemies, then release a wave.","maelstrom-unlock"),"maelstrom-cooldown-seconds",45));
    add("darkheart","Darkheart","&5","Scythe","Sweeping / soul binding",
      s("Dark Attraction","Wide sweeps hit several enemies.","The scythe draws targets inward."),
      cd(s("Soulbound","Bind an enemy in a visible 6s chain.","Bound enemies have Weakness I."),null,35),
      s("Unrestrained","Sweeping attacks strike a wider arc.","Critical blows retain their damage."),
      cd(s("Abyssal Exchange","Swap positions with a visible enemy.","Target: Blindness + Wither V (5s)."),null,60));
    add("hailstorm","Hailstorm","&b","Ice Blaster","Rapid ranged ice attacks",
      cd(act("Icebreaker","Fire a rapid volley of icy bullets.","Each hit deals true damage.","Right Click"),null,10),
      cd(s("Cold Frenzy","Temporarily fire without reloading.","Shots become faster and relentless."),null,90),
      s("Ricochet","Ice bullets can ricochet once.","Land shots from unexpected angles."),
      cd(s("Glacial Rail","Fire a focused, piercing ice rail.","Deals heavy true damage in a line."),null,45));
    add("bloodsbane","Blood's Bane","&d","Sword","Combos / blood echoes",
      s("Bloodlust","Consecutive hits build bonus damage.","The combo fades without attacks."),
      cd(s("Crimson Thread","Mark an enemy with a crimson thread.","Dash toward them; walls block travel.","crimson-thread-unlock"),"crimson-thread-cooldown-seconds",45),
      s("Relentless","Sustained attacks grant a speed boost.","Keep the combo active to retain it.","relentless-unlock"),
      cd(s("Bloodstorm","Create combat echoes during a barrage.","Echoes repeat part of your damage.","bloodstorm-unlock"),"bloodstorm-cooldown-seconds",75));
    // New legendaries agreed in the 2.1.x expansion discussions.
    add("deadpoint","Deadpoint","&3","Spear","Spear mastery / momentum",
      cd(s("Vanguard","Lunge forward once every 10 seconds.","Jabs and charges still work while recharging."),null,10),
      cd(s("Riposte","Block 50% of an incoming attack.","Next jab (5s) sends a pushing phantom thrust."),null,22),
      s("Sweet Spot","Maximum-range jabs gain bonus damage.","Accurate jabs shorten Lunge cooldown."),
      cd(s("Breakneck","Dash with a prepared spear charge.","Maximum 7 actual hearts per charge."),null,45));
    add("faultline","Faultline","&b","Mace","Seismic impacts / aerial combat",
      s("Unrelenting Impact","No special mace cooldown between smashes.","Direct hits cap at 4 actual hearts."),
      cd(s("Upheaval","Launch enemies and yourself upward.","Prepare an immediate aerial smash."),null,22),
      s("Second Wind","Smashes burst you into the air again.","Chain aerial hits with precise timing."),
      cd(s("Earthsplitter","Send three widening seismic waves.","Launch enemies without breaking terrain."),null,60));
    add("parallax","Parallax","&6","Bow","Long-range trickshots / precision",
      cd(s("Bankshot","Arrows can bounce off terrain once.","No ammunition needed; aim each shot carefully."),null,10),
      cd(s("Arcshift","Redirect one arrow while airborne.","Re-aim manually; no target homing."),null,20),
      s("Deadeye","Ricochets and redirects hit harder.","Successful trickshots reduce cooldown."),
      cd(s("Crossfire","Summon two spectral archers at your sides.","Merged beam chains between nearby foes."),null,60));
    add("crescendo","Crescendo","&e","Staff","Spellcraft / precision",
      s("Spellweave","Every third melee hit sends a slash.","Slash travels five blocks forward."),
      cd(s("Runebreak","Release a piercing magical crescent.","Aimed spell, no prior charges needed."),null,16),
      cd(s("Harmonic Guard","Two quick hits create a short barrier.","Absorbs up to 1.5 hearts of damage."),null,20),
      cd(s("Grand Finale","Summon three separately aimed blades.","Their combined hit damage is capped."),null,55));
    add("flicker","Flicker","&a","Dagger","Feints / fast precision",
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
  /**
   * The ONLY canonical layout used by old and new relics: identical headings,
   * unlock states, two-line descriptions, activation labels and cooldown rows.
   * The tint differs intentionally by weapon, never the layout or spacing.
   */
  public static List<String> render(Object type,int spree,boolean test,Object plugin){
    Weapon weapon=CATALOG.get(idOf(type));if(weapon==null)return null;
    int level=Math.max(0,spree);
    List<String> out=new ArrayList<>(37);
    out.add(tabulate("&8&lLEGENDARY &8• ")+gradient(weapon,weapon.title.toUpperCase(Locale.ROOT)));
    out.add(tabulate("&7"+weapon.kind+" &8• &7Spree SMP"));
    out.add(divider(weapon));
    out.add(tint(weapon,true)+"§lABILITIES §8• §7Spree §f"+level);
    for(int i=0;i<4;i++){
      Skill skill=weapon.abilities[i];int at=unlock(weapon,i,plugin);boolean open=test || level>=at;
      out.add("");
      if(!open){
        // Do NOT reveal names, activation inputs, cooldowns or effects of
        // abilities the player has not yet earned.
        out.add("§8◇ §lUNDISCOVERED ABILITY §8[§7"+at+"§8]");
        out.add("§8LOCKED §8• §7Unlock at Spree "+at);
        continue;
      }
      out.add(tint(weapon,true)+"◆ §l"+skill.name.toUpperCase(Locale.ROOT)
        +" §8[§7"+at+"§8]");
      out.add("§8"+(skill.activationOverride==null?SLOTS[i]:skill.activationOverride)
        +" §8• "+tint(weapon,true)+"UNLOCKED");
      for(String line:skill.detail)out.add("§7"+line);
      int seconds=cooldown(weapon,skill,plugin);
      if(seconds>0)out.add("§8Cooldown §8• §f"+seconds+"s");
    }
    out.add("");out.add(divider(weapon));
    if(test)out.add("§b§lTEST COPY §8• §7All abilities unlocked");
    else out.add("§8Current Spree §8• §f"+level);
    return Collections.unmodifiableList(out);
  }
  public static List<String> menuPreview(Object type,int spree,Object plugin,List<String> nativeLore){
    Weapon w=CATALOG.get(idOf(type));if(w==null)return nativeLore;
    int level=Math.max(0,spree);
    List<String> lines=new ArrayList<>();
    // Build the GUI preview from the SAME catalog rather than appending to
    // legacy lore (which leaked locked abilities, stats and enchant names).
    lines.add("§8LEGENDARY §8• "+gradient(w,w.title.toUpperCase(Locale.ROOT)));
    lines.add("§7"+w.kind+" §8• §7Spree SMP");
    lines.add(divider(w));
    lines.add(tint(w,true)+"§lABILITY PROGRESSION §8• §7Spree §f"+level);
    for(int i=0;i<4;i++){
      int at=unlock(w,i,plugin);
      if(level<at){
        lines.add("§8◇ §lUNDISCOVERED ABILITY §8[§7"+at+"§8]");
        lines.add("§8  Unlock at Spree "+at);
      }else{
        Skill skill=w.abilities[i];
        lines.add(tint(w,true)+"◆ §l"+skill.name.toUpperCase(Locale.ROOT)
          +" §8[§7"+at+"§8]");
        lines.add("§7  "+skill.detail[0]);
        lines.add("§7  "+skill.detail[1]);
      }
    }
    lines.add(divider(w));
    return lines;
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
      Object tagged=invoke(pdc,"get",namespacedKey("spreecore","relic",plugin),stringType);
      String id=tagged instanceof String text ? canonicalId(text) : "";
      if(!CATALOG.containsKey(id)){
        // Older legitimate ritual rewards may predate the spreecore:relic tag.
        // Use native LegendaryManager.type() recognition (which honors its
        // legacy migration policy), never a display-name-only guess.
        Object manager=invokeQuiet(plugin,"legendaries");
        id=idOf(invokeQuiet(manager,"type",stack));
        if(!CATALOG.containsKey(id))return false;
      }
      Object byteType=Class.forName("org.bukkit.persistence.PersistentDataType").getField("BYTE").get(null);
      Object flag=invokeQuiet(pdc,"get",namespacedKey("spreecore","test_copy",plugin),byteType);
      boolean test=flag instanceof Number && ((Number)flag).intValue()!=0;
      List<String> expected=render(id,streak,test,plugin);
      Object old=invokeQuiet(meta,"getLore");
      boolean loreChanged=!expected.equals(old);
      boolean metaChanged=ensureVisualMetadata(meta,canonicalId(id)) | ensureCombatAttributes(meta,canonicalId(id));
      if(Set.of("deadpoint","faultline","parallax","crescendo","flicker").contains(id)){
        String expectedName=LegendaryVisualParity.gradientName(id);
        Object oldName=invokeQuiet(meta,"getDisplayName");
        if(expectedName!=null && !expectedName.equals(oldName)){
          invoke(meta,"setDisplayName",expectedName);metaChanged=true;
        }
      }
      // Copper is accessible without Netherite progression. Convert existing
      // new-legendary swords/spears while keeping the serialized item metadata.
      boolean copperChanged=upgradeCopperBase(stack,id);
      if(!loreChanged && !metaChanged && !copperChanged)return false;
      if(loreChanged)invoke(meta,"setLore",expected);
      invoke(stack,"setItemMeta",meta);
      return true;
    }catch(Throwable ignored){return false;}
  }
  /**
   * Central styling, independent of ability unlocks. Items never display
   * vanilla attribute/enchantment tooltip rows or enchant glint; actual
   * enchantments and attributes remain present and functional.
   */
  public static void decorateNativeModel(Object meta,String name){
    String id=canonicalId(name);
    if(!CATALOG.containsKey(id))return;
    ensureVisualMetadata(meta,id);
  }
  private static String modelId(String id){return switch(id){
    case "tundra"->"tundra_tanto";
    case "butcherer"->"blood_butcher";
    case "aquafier"->"aquafier";
    case "bloodsbane"->"bloods_bane";
    default->id;
  };}
  private static boolean ensureVisualMetadata(Object meta,String id){
    boolean changed=false;
    try{
      Object model=namespacedKey("howluma",modelId(id),null);
      Object old=invokeQuiet(meta,"getItemModel");
      if(!model.equals(old)){invoke(meta,"setItemModel",model);changed=true;}
    }catch(Throwable ignored){}
    try{
      Object glint=invokeQuiet(meta,"getEnchantmentGlintOverride");
      if(!Boolean.FALSE.equals(glint)){
        invoke(meta,"setEnchantmentGlintOverride",Boolean.FALSE);changed=true;
      }
    }catch(Throwable ignored){}
    try{
      Class<?> flags=Class.forName("org.bukkit.inventory.ItemFlag");
      Object active=invokeQuiet(meta,"getItemFlags");
      for(String name:new String[]{"HIDE_ENCHANTS","HIDE_ATTRIBUTES","HIDE_STORED_ENCHANTS","HIDE_ADDITIONAL_TOOLTIP"}){
        Object flag;
        try{flag=Enum.valueOf((Class)flags.asSubclass(Enum.class),name);}
        catch(IllegalArgumentException unsupported){continue;}
        if(active instanceof Set<?> set && set.contains(flag))continue;
        Object array=Array.newInstance(flags,1);Array.set(array,0,flag);
        invoke(meta,"addItemFlags",array);changed=true;
      }
    }catch(Throwable ignored){}
    // Preserve the two deliberately enchanted melee weapon variants.
    if("deadpoint".equals(id)||"flicker".equals(id)){
      try{
        Class<?> enchants=Class.forName("org.bukkit.enchantments.Enchantment");
        Object sharp=invokestaticField(enchants,"SHARPNESS");
        if(sharp==null)sharp=invokeStatic(enchants,"getByKey",namespacedKey("minecraft","sharpness",null));
        if(sharp!=null){Object level=invokeQuiet(meta,"getEnchantLevel",sharp);
          if(!(level instanceof Number)||((Number)level).intValue()!=5){invoke(meta,"addEnchant",sharp,5,true);changed=true;}}
      }catch(Throwable ignored){}
    }
    return changed;
  }
  /** Preserve agreed weapon attack stats even for migrated Netherite copies. */
  private static boolean ensureCombatAttributes(Object meta,String id){
    final double damage,speed;
    switch(id){
      case "deadpoint" -> {damage=8;speed=1.0;}
      case "flicker" -> {damage=6;speed=2.0;}
      case "crescendo" -> {damage=8;speed=1.6;}
      default -> {return false;}
    }
    try{
      Class<?> attr=Class.forName("org.bukkit.attribute.Attribute");
      Object dmg=invokestaticField(attr,"ATTACK_DAMAGE"),spd=invokestaticField(attr,"ATTACK_SPEED");
      if(dmg==null)dmg=invokestaticField(attr,"GENERIC_ATTACK_DAMAGE");
      if(spd==null)spd=invokestaticField(attr,"GENERIC_ATTACK_SPEED");
      if(dmg==null||spd==null)return false;
      Class<?> mod=Class.forName("org.bukkit.attribute.AttributeModifier");
      Class<?> operation=Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
      Class<?> group=Class.forName("org.bukkit.inventory.EquipmentSlotGroup");
      Object add=Enum.valueOf((Class)operation.asSubclass(Enum.class),"ADD_NUMBER");
      Object hand=invokestaticField(group,"MAINHAND");if(hand==null)hand=invokestaticField(group,"HAND");
      Constructor<?> ctor=mod.getConstructor(Class.forName("org.bukkit.NamespacedKey"),double.class,operation,group);
      Object[] attrs={dmg,spd};String[] keys={"expansion_damage","expansion_speed"};
      double[] amounts={damage-1,speed-4};
      boolean changed=false;
      for(int i=0;i<2;i++){
        Object targetKey=namespacedKey("spreecore",keys[i],null);
        Object existing=invokeQuiet(meta,"getAttributeModifiers",attrs[i]);
        boolean present=false;
        if(existing instanceof Iterable<?> mods){
          for(Object entry:mods){Object key=invokeQuiet(entry,"getKey");
            if(targetKey.equals(key)){present=true;break;}
          }
        }
        if(!present){
          Object m=ctor.newInstance(targetKey,amounts[i],add,hand);
          invoke(meta,"addAttributeModifier",attrs[i],m);changed=true;
        }
      }
      return changed;
    }catch(Throwable ignored){return false;}
  }
  private static boolean upgradeCopperBase(Object stack,String id){
    String wanted=switch(id){
      case "deadpoint"->"COPPER_SPEAR";
      case "crescendo","flicker"->"COPPER_SWORD";
      default->null;
    };
    if(wanted==null)return false;
    try{
      Object prev=invoke(stack,"getType");
      if(wanted.equals(String.valueOf(prev)))return false;
      Class<?> material=Class.forName("org.bukkit.Material");
      Object next=Enum.valueOf((Class)material.asSubclass(Enum.class),wanted);
      invoke(stack,"setType",next);
      return true;
    }catch(Throwable ignored){return false;}
  }
  private static Object invokestaticField(Class<?> type,String name){
    try{return type.getField(name).get(null);}catch(Throwable ignored){return null;}
  }
  private static Object invokeStatic(Class<?> type,String name,Object... args)throws Exception{
    for(Method method:type.getMethods()){
      if(!Modifier.isStatic(method.getModifiers()) || !method.getName().equals(name)
          || method.getParameterCount()!=args.length)continue;
      Class<?>[] types=method.getParameterTypes();boolean works=true;
      for(int i=0;i<args.length;i++)if(args[i]!=null && !types[i].isInstance(args[i]))works=false;
      if(works)return method.invoke(null,args);
    }
    return null;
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
    return PublicBukkitMethods.call(object,name,args);
  }
}
