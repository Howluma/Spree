package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * Hailstorm's shots are simulated by FinalLegendaries1868$Shot, not actual
 * Snowball entities. This class anchors a custom three-dimensional ItemDisplay
 * to that exact hitbox simulation instead of spawning a misleading prop at the
 * shooter's feet. Rail shots use the SAME ice-core mesh, scaled up.
 */
public final class HailstormVisuals {
  private HailstormVisuals() {}
  private record Track(Object display, long created, boolean rail) {}
  private record Charge(Object player, Object display, long started) {}
  private static final Map<Object,Track> shots=new IdentityHashMap<>();
  private static final Map<UUID,Charge> charges=new HashMap<>();
  private static final Set<String> warned=new HashSet<>();
  private static Object plugin, task;
  private static long ticks;
  private static Object call(Object obj,String method,Object... args)throws Exception{return PublicBukkitMethods.call(obj,method,args);}
  private static Object maybe(Object obj,String method,Object...args){try{return obj==null?null:call(obj,method,args);}catch(Throwable ignored){return null;}}
  private static Object field(Object obj,String name)throws Exception{
    Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
  }
  private static void setField(Object obj,String name,Object value)throws Exception{
    Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);f.set(obj,value);
  }
  @SuppressWarnings({"unchecked","rawtypes"})
  private static Object en(String path,String value)throws Exception{return Enum.valueOf((Class)Class.forName(path).asSubclass(Enum.class),value);}
  private static void warning(String place,Throwable error){
    if(!warned.add(place))return;
    Object logger=maybe(plugin,"getLogger");
    Logger log=logger instanceof Logger l?l:Logger.getLogger("SpreeCore");
    log.warning("[Hailstorm FX] "+place+": "+error);
  }
  public static void install(Object p){
    if(task!=null)return;
    plugin=p;
    try{
      Object scheduler=call(call(p,"getServer"),"getScheduler");
      task=call(scheduler,"runTaskTimer",p,(Runnable)HailstormVisuals::tick,1L,1L);
    }catch(Throwable error){warning("scheduler",error);}
  }
  public static void shutdown(){
    for(Track x:shots.values())maybe(x.display,"remove");shots.clear();
    for(Charge x:charges.values())maybe(x.display,"remove");charges.clear();
    maybe(task,"cancel");task=null;plugin=null;ticks=0;
  }
  private static Object newDisplay(Object loc,String model,float size)throws Exception{
    Object world=call(loc,"getWorld");
    Object entity=call(world,"spawn",loc,Class.forName("org.bukkit.entity.ItemDisplay"));
    try {
      call(entity,"setPersistent",false);call(entity,"setGravity",false);
      call(entity,"setInvulnerable",true);call(entity,"setSilent",true);
      call(entity,"setTeleportDuration",1);call(entity,"setInterpolationDuration",2);
      call(entity,"setBillboard",en("org.bukkit.entity.Display$Billboard","FIXED"));
      call(entity,"setItemDisplayTransform",en("org.bukkit.entity.ItemDisplay$ItemDisplayTransform","FIXED"));
      Object paper=en("org.bukkit.Material","PAPER");
      Object item=Class.forName("org.bukkit.inventory.ItemStack").getConstructor(Class.forName("org.bukkit.Material")).newInstance(paper);
      Object meta=call(item,"getItemMeta");
      Object key=Class.forName("org.bukkit.NamespacedKey").getConstructor(String.class,String.class).newInstance("howluma",model);
      call(meta,"setItemModel",key);
      maybe(meta,"setEnchantmentGlintOverride",Boolean.FALSE);
      call(item,"setItemMeta",meta);
      call(entity,"setItemStack",item);
      resize(entity,size);
      return entity;
    }catch(Throwable error){maybe(entity,"remove");throw error;}
  }
  private static void resize(Object entity,float v)throws Exception{
    Object old=call(entity,"getTransformation");
    Object scale=call(old,"getScale");call(scale,"set",v,v,v);
    Object next=Class.forName("org.bukkit.util.Transformation")
      .getConstructor(Class.forName("org.joml.Vector3f"),Class.forName("org.joml.Quaternionf"),
            Class.forName("org.joml.Vector3f"),Class.forName("org.joml.Quaternionf"))
      .newInstance(call(old,"getTranslation"),call(old,"getLeftRotation"),scale,call(old,"getRightRotation"));
    call(entity,"setTransformation",next);
  }
  /** Invoked immediately after the native shot is registered. */
  public static void onShot(Object nativeShot){
    if(nativeShot==null||plugin==null)return;
    try{
      boolean rail=Boolean.TRUE.equals(field(nativeShot,"rail"));
      Object loc=call(field(nativeShot,"pos"),"clone");
      // Spawn FIRST. If the custom model fails, leave the original BlockDisplay
      // in place so combat still has an intelligible visual indicator.
      Object display=newDisplay(loc,rail?"fx_hailstorm_railshot":"fx_hailstorm_bullet",rail?2.55f:0.72f);
      Object old=field(nativeShot,"visual");
      if(old!=null){maybe(old,"remove");setField(nativeShot,"visual",null);}
      Object owner=field(nativeShot,"owner");
      if(owner instanceof UUID id){Charge ch=charges.remove(id);if(ch!=null)maybe(ch.display,"remove");}
      shots.put(nativeShot,new Track(display,ticks,rail));
    }catch(Throwable e){warning("spawn",e);}
  }
  /** Invoked before native shot is discarded; does not alter native shot data. */
  public static void onRemove(Object nativeShot){
    Track track=shots.remove(nativeShot);
    if(track!=null)maybe(track.display,"remove");
  }
  /** Called only when the native railshot active actually begins its 15-tick charge. */
  public static void beginCharge(Object player){
    if(player==null||plugin==null)return;
    try{
      Object uid=call(player,"getUniqueId");if(!(uid instanceof UUID id))return;
      Charge prior=charges.remove(id);if(prior!=null)maybe(prior.display,"remove");
      Object location=chargeLocation(player);
      Object display=newDisplay(location,"fx_hailstorm_railshot",1.2f);
      charges.put(id,new Charge(player,display,ticks));
    }catch(Throwable err){warning("charge",err);}
  }
  private static Object chargeLocation(Object player)throws Exception{
    Object eye=call(player,"getEyeLocation"),direction=call(eye,"getDirection");
    Object ahead=call(direction,"multiply",1.9);
    return call(eye,"add",ahead);
  }
  private static void tick(){
    ++ticks;
    for(var it=shots.entrySet().iterator();it.hasNext();){
      var entry=it.next();Track track=entry.getValue();
      try{
        if(ticks-track.created>100 || Boolean.FALSE.equals(maybe(track.display,"isValid"))){
          maybe(track.display,"remove");it.remove();continue;
        }
        Object pos=field(entry.getKey(),"pos");
        if(pos!=null)call(track.display,"teleport",call(pos,"clone"));
      }catch(Throwable err){maybe(track.display,"remove");it.remove();warning("tracking",err);}
    }
    for(var it=charges.entrySet().iterator();it.hasNext();){
      var entry=it.next();Charge ch=entry.getValue();
      try{
        long age=ticks-ch.started;
        if(age>=15||!Boolean.TRUE.equals(maybe(ch.player,"isOnline"))){
          maybe(ch.display,"remove");it.remove();continue;
        }
        Object pos=chargeLocation(ch.player);
        call(ch.display,"teleport",pos);
        resize(ch.display,(float)(1.2+0.95*age/15.0+0.13*Math.sin(age*.85)));
      }catch(Throwable err){maybe(ch.display,"remove");it.remove();warning("charge tracking",err);}
    }
  }
}
