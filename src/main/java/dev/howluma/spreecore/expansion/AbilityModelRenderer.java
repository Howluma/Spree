package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Logger;

/**
 * Visible, oriented 3D model effects for Paper 1.21.11.
 *
 * The resource pack contains voxel models at howluma:item/fx_*. ItemDisplay
 * is vanilla's 3D model renderer; this is not a particle replacement texture.
 * The model is spawned fixed in world space, scaled and animated on the MAIN
 * thread. Preview via /legendary previewfx <model> to audit one model at a time.
 */
public final class AbilityModelRenderer {
  private AbilityModelRenderer() {}
  public static final Set<String> EFFECTS=Set.of(
    "abyssal_exchange","aquifer_wave","blood_butcher_cleave","bloodsbane_echo",
    "crescendo_blade","crescendo_rune","crescendo_slash","crimson_thread",
    "darkheart_sweep","deadpoint_dash","faultline_launch","faultline_wave",
    "flicker_afterimage","flicker_cut","hailstorm_bullet","hailstorm_railshot","hailstorm_frenzy",
    "parallax_archer","parallax_beam","parallax_ricochet","phantom_thrust",
    "soulbound_chain","stormbreaker_cloud","tundra_freeze");
  private static final Set<String> warned=new HashSet<>();
  public static int previewCount(){return EFFECTS.size();}

  private static Object call(Object o,String method,Object...args)throws Exception{return PublicBukkitMethods.call(o,method,args);}
  private static Object maybe(Object o,String method,Object...args){try{return o==null?null:call(o,method,args);}catch(Throwable ignored){return null;}}
  private static Object api(String cls)throws ClassNotFoundException{return Class.forName(cls);}
  private static Object key(String name)throws Exception {
    Class<?> c=Class.forName("org.bukkit.NamespacedKey");
    return c.getConstructor(String.class,String.class).newInstance("howluma",name);
  }
  private static Object enumValue(String cl,String name)throws Exception{
    return Enum.valueOf((Class)Class.forName(cl).asSubclass(Enum.class),name);
  }
  private static Object copy(Object o)throws Exception{return call(o,"clone");}
  private static Object at(Object o)throws Exception{return call(o,"getLocation");}
  private static Object direction(Object location)throws Exception{return call(location,"getDirection");}
  private static void log(Object plugin,String model,Throwable error){
    // One warning per failed effect model. The prior implementation silently
    // replaced every broken model with particles, masking the actual failure.
    if(!warned.add(model))return;
    Object l=maybe(plugin,"getLogger");
    Logger logger=l instanceof Logger x?x:Logger.getLogger("SpreeCore");
    logger.warning("[Legendary FX] Model '"+model+"' could not render: "+error);
  }
  private static Object scaled(Object display,float size){
    try {
      Object current=call(display,"getTransformation");
      Object t=call(current,"getTranslation");
      Object r1=call(current,"getLeftRotation");
      Object r2=call(current,"getRightRotation");
      Object s=call(current,"getScale");
      call(s,"set",size,size,size);
      Class<?> clazz=Class.forName("org.bukkit.util.Transformation");
      Object replacement=clazz.getConstructor(Class.forName("org.joml.Vector3f"),Class.forName("org.joml.Quaternionf"),
          Class.forName("org.joml.Vector3f"),Class.forName("org.joml.Quaternionf")).newInstance(t,r1,s,r2);
      call(display,"setTransformation",replacement);
    }catch(Throwable ignored){}
    return display;
  }
  private static float size(String fx){return switch(fx){
    case "parallax_archer"->1.55f;
    case "faultline_wave","aquifer_wave","abyssal_exchange"->1.6f;
    case "phantom_thrust","crescendo_blade","crescendo_slash"->1.3f;
    case "flicker_afterimage"->1.3f;
    case "hailstorm_bullet"->0.72f;
    case "hailstorm_railshot"->2.1f;
    case "parallax_beam"->1.35f;
    default->1.05f;
  };}
  private static boolean flyForward(String fx){return Set.of(
      "phantom_thrust","crescendo_slash","crescendo_blade","parallax_beam",
      "hailstorm_bullet","hailstorm_railshot","deadpoint_dash","blood_butcher_cleave").contains(fx);}
  private static boolean expanding(String fx){return Set.of(
      "faultline_wave","faultline_launch","aquifer_wave","abyssal_exchange",
      "tundra_freeze","bloodsbane_echo","darkheart_sweep","flicker_cut",
      "parallax_ricochet","hailstorm_frenzy").contains(fx);}

  /** 
   * @return true only when the 3D model was successfully spawned. All
   * failures are logged (once per model), not silently called successful.
   */
  public static boolean spawn(Object plugin,Object subject,String effect,int ticks){
    if(plugin==null||subject==null||!EFFECTS.contains(effect))return false;
    Object display=null;
    try {
      Object initial=at(subject);
      Object world=call(subject,"getWorld");
      if(world==null||initial==null)return false;
      if(Set.of("phantom_thrust","crescendo_slash","crescendo_blade","parallax_beam","hailstorm_bullet").contains(effect)){
        Object shift=direction(initial);call(shift,"multiply",0.6);
        call(initial,"add",shift);
      }
      Class<?> displayType=Class.forName("org.bukkit.entity.ItemDisplay");
      display=call(world,"spawn",initial,displayType);
      // Mark transient immediately; aborted renders cannot litter the world.
      maybe(display,"setPersistent",false);
      maybe(display,"setGravity",false);
      maybe(display,"setInvulnerable",true);
      maybe(display,"setSilent",true);
      maybe(display,"setTeleportDuration",3);
      maybe(display,"setInterpolationDuration",3);
      Object billboard=enumValue("org.bukkit.entity.Display$Billboard","FIXED");
      call(display,"setBillboard",billboard);
      Object held=enumValue("org.bukkit.entity.ItemDisplay$ItemDisplayTransform","FIXED");
      call(display,"setItemDisplayTransform",held);
      Object paper=enumValue("org.bukkit.Material","PAPER");
      Object stack=Class.forName("org.bukkit.inventory.ItemStack").getConstructor(Class.forName("org.bukkit.Material")).newInstance(paper);
      Object meta=call(stack,"getItemMeta");
      call(meta,"setItemModel",key("fx_"+effect));
      maybe(meta,"setEnchantmentGlintOverride",Boolean.FALSE);
      call(stack,"setItemMeta",meta);
      call(display,"setItemStack",stack);
      scaled(display,size(effect));
      int ttl=Math.max(10,Math.min(ticks,100));
      Object scheduler=call(call(plugin,"getServer"),"getScheduler");
      Object fixed=display;
      Object start=copy(initial);
      Object facing=direction(initial);
      final long[] age={0};
      final Object[] task={null};
      Runnable animation=()->{
        try {
          long t=++age[0];
          if(t>=ttl){maybe(fixed,"remove");if(task[0]!=null)maybe(task[0],"cancel");return;}
          Object location=copy(start);
          if(flyForward(effect)){
            // Do not create duplicate pseudo-projectiles that drift from an
            // existing arrow; they follow the real entity when possible.
            Object current=maybe(subject,"getLocation");
            String type=String.valueOf(maybe(subject,"getType"));
            if(current!=null && (type.contains("ARROW") || type.contains("SNOWBALL"))) location=current;
            else {
              Object step=copy(facing);
              call(step,"multiply",Math.min(8.0,t*0.55));
              call(location,"add",step);
            }
          }
          call(fixed,"teleport",location);
          if(expanding(effect)){
            float k=(float)(size(effect)*(0.65+0.55*Math.sin(Math.PI*Math.min(1,(double)t/ttl))));
            scaled(fixed,k);
          }
        }catch(Throwable error){
          maybe(fixed,"remove");if(task[0]!=null)maybe(task[0],"cancel");log(plugin,effect,error);
        }
      };
      task[0]=call(scheduler,"runTaskTimer",plugin,animation,1L,1L);
      return true;
    }catch(Throwable error){
      if(display!=null)maybe(display,"remove");
      log(plugin,effect,error);
      return false;
    }
  }
}
