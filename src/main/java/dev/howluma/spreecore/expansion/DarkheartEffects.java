package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * Visual/debuff bridge for the REAL FinalLegendaries1868 Darkheart state.
 *
 * We do not maintain a duplicate skill cooldown, hitbox or chain timer: the
 * original implementation remains the source of truth. One ItemDisplay per
 * visible chain link is kept at the midline between the actual two players.
 * No asynchronous Bukkit calls, and all displays are non-persistent.
 */
public final class DarkheartEffects {
  private DarkheartEffects() {}
  private static final String NATIVE = "dev.howluma.spreecore.FinalLegendaries1868";
  private static final String MODEL_CHAIN = "fx_soulbound_chain";
  private static final String MODEL_EXCHANGE = "fx_abyssal_exchange";
  private static final Map<UUID,Link> active = new HashMap<>();
  private static Object plugin;
  private static long lastTick = -1;
  private static boolean warned;

  private static final class Link {
    final UUID victim;
    final List<Object> segments = new ArrayList<>();
    Link(UUID victim){this.victim=victim;}
    void remove(){for(Object entity:segments)quiet(entity,"remove");segments.clear();}
  }
  public static void install(Object instance){plugin=instance; warned=false;}
  public static void shutdown(){for(Link link:active.values())link.remove();active.clear();plugin=null;lastTick=-1;}

  /** Invoked once per native tick, after the original chain state is updated. */
  public static void tick(Object nativeManager){
    if(plugin==null||nativeManager==null)return;
    try {
      long tick=((Number)field(nativeManager,"tick")).longValue();
      if(tick==lastTick)return;
      lastTick=tick;
      @SuppressWarnings("unchecked") Map<UUID,Object> chains=(Map<UUID,Object>)field(nativeManager,"chains");
      Set<UUID> live=new HashSet<>();
      for(Map.Entry<UUID,Object> entry:new ArrayList<>(chains.entrySet())){
        UUID casterId=entry.getKey();Object chain=entry.getValue();
        UUID targetId=(UUID)field(chain,"target");
        long end=((Number)field(chain,"end")).longValue();
        if(end<=tick)continue;
        Object caster=player(casterId),victim=player(targetId);
        if(caster==null||victim==null||!sameWorld(caster,victim)||!online(caster)||!online(victim))continue;
        live.add(casterId);
        Link link=active.get(casterId);
        if(link==null || !link.victim.equals(targetId)){
          if(link!=null)link.remove();
          link=new Link(targetId);active.put(casterId,link);
          cue(caster,"howluma:ability.darkheart",0.9f,0.72f);
          cue(victim,"minecraft:block.chain.place",1.0f,0.66f);
          // Do not modify the original six-second chain length or cooldown.
        }
        // The debuff belongs to the real native chain. Never allow one cast
        // to create another duplicate timer or weaken other unrelated players.
        if(tick%5==0)weakness(victim);
        if(tick%3==0 || link.segments.isEmpty())position(link,caster,victim);
      }
      for(Iterator<Map.Entry<UUID,Link>> it=active.entrySet().iterator();it.hasNext();){
        Map.Entry<UUID,Link> pair=it.next();
        if(!live.contains(pair.getKey())){pair.getValue().remove();it.remove();}
      }
    }catch(Throwable ex){
      if(!warned){warned=true;log("Darkheart chain display temporarily unavailable: "+ex);}
      shutdownDisplaysOnly();
    }
  }

  /** Called ONLY after both of the original exchange teleports succeeded. */
  public static void exchangeSuccessful(Object caster,Object target){
    if(plugin==null||target==null)return;
    try {
      // Wither V == amplifier 4. Five seconds == exactly 100 ticks.
      potion(target,"BLINDNESS",100,0,true,true);
      potion(target,"WITHER",100,4,true,true);
      cue(target,"howluma:ability.darkheart",1.15f,0.65f);
      cue(caster,"minecraft:entity.enderman.teleport",0.9f,1.1f);
      Object loc=call(target,"getLocation");loc=call(loc,"add",0.0,1.15,0.0);
      transientModel(target,loc,MODEL_EXCHANGE,26);
      Object atCaster=call(caster,"getLocation");atCaster=call(atCaster,"add",0.0,1.15,0.0);
      transientModel(caster,atCaster,MODEL_EXCHANGE,18);
    }catch(Throwable ex){log("Abyssal Exchange visuals/debuffs failed: "+ex);}
  }
  private static void weakness(Object target){
    // Weakness I applies while tethered; a short refresh prevents a lingering
    // multi-second debuff if the original chain is broken early.
    try{
      Object type=potionType("WEAKNESS");
      Object previous=quiet(target,"getPotionEffect",type);
      if(previous!=null){
        int amplifier=((Number)call(previous,"getAmplifier")).intValue();
        int duration=((Number)call(previous,"getDuration")).intValue();
        if(amplifier>0 || (amplifier==0 && duration>40))return; // preserve existing stronger/longer effects
      }
      potion(target,"WEAKNESS",16,0,false,true);
    }catch(Throwable ex){if(!warned){warned=true;log("Weakness application unavailable: "+ex);}}
  }
  private static void potion(Object victim,String typeName,int ticks,int amplifier,boolean particles,boolean icon)throws Exception{
    Object type=potionType(typeName);
    Class<?> cls=Class.forName("org.bukkit.potion.PotionEffect");
    Object effect=cls.getConstructor(Class.forName("org.bukkit.potion.PotionEffectType"),int.class,int.class,boolean.class,boolean.class,boolean.class)
      .newInstance(type,ticks,amplifier,false,particles,icon);
    call(victim,"addPotionEffect",effect);
  }
  private static Object potionType(String name)throws Exception{
    return Class.forName("org.bukkit.potion.PotionEffectType").getField(name).get(null);
  }
  private static void position(Link link,Object caster,Object victim)throws Exception{
    Object a=call(caster,"getLocation"),b=call(victim,"getLocation");
    double ax=num(call(a,"getX")),ay=num(call(a,"getY"))+1.15,az=num(call(a,"getZ"));
    double bx=num(call(b,"getX")),by=num(call(b,"getY"))+1.15,bz=num(call(b,"getZ"));
    double dx=bx-ax,dy=by-ay,dz=bz-az;
    double length=Math.sqrt(dx*dx+dy*dy+dz*dz);
    int wanted=Math.max(1,Math.min(12,(int)Math.ceil(length/.72)));
    while(link.segments.size()>wanted)quiet(link.segments.remove(link.segments.size()-1),"remove");
    Object world=call(caster,"getWorld");
    Object direction=Class.forName("org.bukkit.util.Vector").getConstructor(double.class,double.class,double.class).newInstance(dx,dy,dz);
    for(int i=0;i<wanted;i++){
      double t=(i+0.5)/wanted;
      Object spot=call(a,"clone");
      call(spot,"setX",ax+dx*t);call(spot,"setY",ay+dy*t);call(spot,"setZ",az+dz*t);
      call(spot,"setDirection",direction);
      if(i>=link.segments.size())link.segments.add(makeDisplay(world,spot,MODEL_CHAIN));
      else quiet(link.segments.get(i),"teleport",spot);
    }
  }
  private static Object makeDisplay(Object world,Object location,String model)throws Exception{
    Class<?> displayClass=Class.forName("org.bukkit.entity.ItemDisplay");
    Object entity=call(world,"spawn",location,displayClass);
    // Before doing any fallible rendering calls, the entity is already marked
    // transient so a failed resource model won't leave permanent entities.
    quiet(entity,"setPersistent",false);quiet(entity,"setGravity",false);
    quiet(entity,"setInvulnerable",true);quiet(entity,"setSilent",true);
    quiet(entity,"setTeleportDuration",3);
    Object billboard=Enum.valueOf((Class)Class.forName("org.bukkit.entity.Display$Billboard").asSubclass(Enum.class),"FIXED");
    call(entity,"setBillboard",billboard);
    Object material=Enum.valueOf((Class)Class.forName("org.bukkit.Material").asSubclass(Enum.class),"PAPER");
    Object item=Class.forName("org.bukkit.inventory.ItemStack").getConstructor(Class.forName("org.bukkit.Material")).newInstance(material);
    Object meta=call(item,"getItemMeta");
    Object key=Class.forName("org.bukkit.NamespacedKey").getConstructor(String.class,String.class).newInstance("howluma",model);
    call(meta,"setItemModel",key);
    quiet(meta,"setEnchantmentGlintOverride",false);
    call(item,"setItemMeta",meta);call(entity,"setItemStack",item);
    return entity;
  }
  private static void transientModel(Object subject,Object location,String model,int life)throws Exception{
    Object display=makeDisplay(call(subject,"getWorld"),location,model);
    Object scheduler=call(call(plugin,"getServer"),"getScheduler");
    call(scheduler,"runTaskLater",plugin,(Runnable)()->quiet(display,"remove"),(long)life);
  }
  private static void cue(Object player,String sound,float volume,float pitch){
    try{Object world=call(player,"getWorld");call(world,"playSound",call(player,"getLocation"),sound,volume,pitch);}catch(Throwable ignored){}
  }
  private static Object player(UUID id)throws Exception{
    return Class.forName("org.bukkit.Bukkit").getMethod("getPlayer",UUID.class).invoke(null,id);
  }
  private static boolean sameWorld(Object a,Object b){return Objects.equals(quiet(a,"getWorld"),quiet(b,"getWorld"));}
  private static boolean online(Object p){return Boolean.TRUE.equals(quiet(p,"isOnline"))&&!Boolean.TRUE.equals(quiet(p,"isDead"));}
  private static void shutdownDisplaysOnly(){for(Link l:active.values())l.remove();active.clear();}
  private static Object field(Object target,String name)throws Exception{
    Class<?> cls=target.getClass();Field f=null;
    while(cls!=null){try{f=cls.getDeclaredField(name);break;}catch(NoSuchFieldException e){cls=cls.getSuperclass();}}
    if(f==null)throw new NoSuchFieldException(name);
    f.setAccessible(true);return f.get(target);
  }
  private static Object call(Object target,String method,Object...args)throws Exception{
    if(target==null)throw new IllegalArgumentException(method+" on null");
    for(Method m:target.getClass().getMethods()){
      if(!m.getName().equals(method)||m.getParameterCount()!=args.length)continue;
      Class<?>[] types=m.getParameterTypes();boolean match=true;
      for(int i=0;i<types.length;i++){
        if(args[i]==null){if(types[i].isPrimitive())match=false;continue;}
        Class<?> t=types[i];if(t.isPrimitive())t=switch(t.getName()){
          case "int"->Integer.class;case "long"->Long.class;case "float"->Float.class;
          case "double"->Double.class;case "boolean"->Boolean.class;default->t;
        };
        if(!t.isAssignableFrom(args[i].getClass())){match=false;break;}
      }
      if(match){try{return m.invoke(target,args);}catch(InvocationTargetException err){Throwable e=err.getCause();if(e instanceof Exception ex)throw ex;throw new RuntimeException(e);}}
    }
    throw new NoSuchMethodException(method+Arrays.toString(args));
  }
  private static Object quiet(Object o,String method,Object...args){try{return call(o,method,args);}catch(Throwable ignored){return null;}}
  private static double num(Object n){return n instanceof Number?((Number)n).doubleValue():0;}
  private static void log(String message){Object logger=quiet(plugin,"getLogger");if(logger instanceof Logger l)l.warning("[Darkheart] "+message);}
}
