package dev.howluma.spreecore.expansion;

import java.util.*;
import java.util.logging.Logger;

/** Animated 3D ItemDisplay voxel effects for Paper 1.21.11; not flat particles. */
public final class AbilityModelRenderer {
  private AbilityModelRenderer(){}
  public static final Set<String> EFFECTS=Set.of(
    "abyssal_exchange","aquifer_wave","blood_butcher_cleave","bloodsbane_echo",
    "crescendo_blade","crescendo_rune","crescendo_slash","crimson_thread",
    "darkheart_sweep","deadpoint_dash","faultline_launch","faultline_wave",
    "flicker_afterimage","flicker_cut","hailstorm_bullet","hailstorm_frenzy",
    "parallax_archer","parallax_beam","parallax_ricochet","phantom_thrust",
    "soulbound_chain","stormbreaker_cloud","tundra_freeze");
  private static final Set<String> warned=new HashSet<>();
  public static int previewCount(){return EFFECTS.size();}
  private static Object call(Object o,String method,Object...args)throws Exception{
    return PublicBukkitMethods.call(o,method,args);
  }
  private static Object maybe(Object o,String method,Object...args){
    try{return o==null?null:call(o,method,args);}catch(Throwable ignored){return null;}
  }
  private static Object key(String name)throws Exception{
    Class<?> c=Class.forName("org.bukkit.NamespacedKey");
    return c.getConstructor(String.class,String.class).newInstance("howluma",name);
  }
  private static Object enumValue(String cl,String name)throws Exception{
    return Enum.valueOf((Class)Class.forName(cl).asSubclass(Enum.class),name);
  }
  private static Object copy(Object o)throws Exception{return call(o,"clone");}
  private static Object direction(Object loc)throws Exception{return call(loc,"getDirection");}
  private static void warn(Object plugin,String name,Throwable error){
    if(!warned.add(name))return;
    Object value=maybe(plugin,"getLogger");
    Logger log=value instanceof Logger x?x:Logger.getLogger("SpreeCore");
    log.warning("[Legendary FX] Model '"+name+"' could not render: "+error);
  }
  private static float size(String fx){return switch(fx){
    case "parallax_archer"->1.55f;
    case "faultline_wave","aquifer_wave","abyssal_exchange"->1.6f;
    case "phantom_thrust","crescendo_blade","crescendo_slash"->1.3f;
    case "flicker_afterimage"->1.3f;
    case "hailstorm_bullet"->0.72f;
    case "parallax_beam"->1.35f;
    default->1.05f;
  };}
  private static boolean fly(String fx){return Set.of(
    "phantom_thrust","crescendo_slash","crescendo_blade","parallax_beam",
    "hailstorm_bullet","deadpoint_dash","blood_butcher_cleave").contains(fx);
  }
  private static boolean expand(String fx){return Set.of(
    "faultline_wave","faultline_launch","aquifer_wave","abyssal_exchange",
    "tundra_freeze","bloodsbane_echo","darkheart_sweep","flicker_cut",
    "parallax_ricochet","hailstorm_frenzy").contains(fx);
  }
  private static Object scale(Object display,float value){
    try{
      Object t=call(display,"getTransformation");
      Object translation=call(t,"getTranslation");
      Object left=call(t,"getLeftRotation");
      Object right=call(t,"getRightRotation");
      Object scl=call(t,"getScale");
      call(scl,"set",value,value,value);
      Class<?> type=Class.forName("org.bukkit.util.Transformation");
      Object replacement=type.getConstructor(Class.forName("org.joml.Vector3f"),
        Class.forName("org.joml.Quaternionf"),Class.forName("org.joml.Vector3f"),
        Class.forName("org.joml.Quaternionf")).newInstance(translation,left,scl,right);
      call(display,"setTransformation",replacement);
    }catch(Throwable ignored){}
    return display;
  }
  /** Spawn a non-persistent model, animate it on the server main thread and clean it up. */
  public static boolean spawn(Object plugin,Object subject,String effect,int ticks){
    if(plugin==null||subject==null||!EFFECTS.contains(effect))return false;
    Object display=null;
    try{
      Object initial=call(subject,"getLocation");
      Object world=call(subject,"getWorld");
      if(world==null||initial==null)return false;
      if(Set.of("phantom_thrust","crescendo_slash","crescendo_blade","parallax_beam","hailstorm_bullet").contains(effect)){
        Object shift=direction(initial);call(shift,"multiply",0.6);
        call(initial,"add",shift);
      }
      Class<?> displayType=Class.forName("org.bukkit.entity.ItemDisplay");
      display=call(world,"spawn",initial,displayType);
      maybe(display,"setPersistent",false);
      maybe(display,"setGravity",false);
      maybe(display,"setInvulnerable",true);
      maybe(display,"setSilent",true);
      maybe(display,"setTeleportDuration",3);
      maybe(display,"setInterpolationDuration",3);
      call(display,"setBillboard",enumValue("org.bukkit.entity.Display$Billboard","FIXED"));
      call(display,"setItemDisplayTransform",enumValue("org.bukkit.entity.ItemDisplay$ItemDisplayTransform","FIXED"));
      Object paper=enumValue("org.bukkit.Material","PAPER");
      Object stack=Class.forName("org.bukkit.inventory.ItemStack").getConstructor(Class.forName("org.bukkit.Material")).newInstance(paper);
      Object meta=call(stack,"getItemMeta");
      call(meta,"setItemModel",key("fx_"+effect));
      maybe(meta,"setEnchantmentGlintOverride",Boolean.FALSE);
      call(stack,"setItemMeta",meta);
      call(display,"setItemStack",stack);
      scale(display,size(effect));
      int ttl=Math.max(10,Math.min(ticks,100));
      Object scheduler=call(call(plugin,"getServer"),"getScheduler");
      Object entity=display;
      Object start=copy(initial);
      Object facing=direction(initial);
      final long[] age={0};
      final Object[] task={null};
      Runnable animation=()->{
        try{
          long t=++age[0];
          if(t>=ttl){maybe(entity,"remove");if(task[0]!=null)maybe(task[0],"cancel");return;}
          Object location=copy(start);
          if(fly(effect)){
            Object current=maybe(subject,"getLocation");
            String type=String.valueOf(maybe(subject,"getType"));
            if(current!=null&&(type.contains("ARROW")||type.contains("SNOWBALL")))location=current;
            else{
              Object move=copy(facing);
              call(move,"multiply",Math.min(8.0,t*0.55));
              call(location,"add",move);
            }
          }
          call(entity,"teleport",location);
          if(expand(effect)){
            float factor=(float)(size(effect)*(0.65+0.55*Math.sin(Math.PI*Math.min(1,(double)t/ttl))));
            scale(entity,factor);
          }
        }catch(Throwable ex){
          maybe(entity,"remove");
          if(task[0]!=null)maybe(task[0],"cancel");
          warn(plugin,effect,ex);
        }
      };
      task[0]=call(scheduler,"runTaskTimer",plugin,animation,1L,1L);
      return true;
    }catch(Throwable ex){
      if(display!=null)maybe(display,"remove");
      warn(plugin,effect,ex);
      return false;
    }
  }
}
