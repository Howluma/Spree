package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.*;

/**
 * Combat-readable legendary effects: vanilla particles plus optional flat,
 * resource-pack sprite ItemDisplays. No custom voxel meshes, oversized
 * model geometry, or simulated projectiles that can obscure hitboxes.
 *
 * The visual system is deliberately optional. If the pack or a display API is
 * missing, the attack and its sound/particles still work independently.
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
  // Only major, occasional cues need an ItemDisplay. Everything else stays
  // as simple unobtrusive particles, as in the original legendary abilities.
  private static final Set<String> ICONS=Set.of(
     "phantom_thrust","parallax_archer","crescendo_blade","flicker_afterimage",
     "hailstorm_railshot","abyssal_exchange","crimson_thread");
  private static final Set<String> WARNED=new HashSet<>();

  private static Object call(Object o,String method,Object...args)throws Exception{return PublicBukkitMethods.call(o,method,args);}
  private static Object quiet(Object o,String method,Object...args){try{return o==null?null:call(o,method,args);}catch(Throwable e){return null;}}
  private static void warn(Object plugin,String name,Throwable cause){
    if(!WARNED.add(name+":"+cause.getClass().getSimpleName()))return;
    Object logger=quiet(plugin,"getLogger");
    if(logger instanceof Logger l)l.warning("[Legendary FX] "+name+": "+cause);
  }
  @SuppressWarnings({"rawtypes","unchecked"})
  private static Object value(String klass,String name)throws Exception{
    return Enum.valueOf((Class)Class.forName(klass).asSubclass(Enum.class),name);
  }
  private static Object particle(Object world,Object at,String name,int count,double spread){
    try{
      Object type=value("org.bukkit.Particle",name);
      return call(world,"spawnParticle",type,at,count,spread,spread*.65,spread);
    }catch(Throwable error){return null;}
  }
  private static void effectParticles(Object world,Object at,String fx){
    String particle=switch(fx){
      case "faultline_launch","faultline_wave","deadpoint_dash"->"CLOUD";
      case "hailstorm_bullet","hailstorm_railshot","hailstorm_frenzy","tundra_freeze"->"SNOWFLAKE";
      case "crescendo_rune","crescendo_blade","crescendo_slash","parallax_archer"->"ENCHANT";
      case "parallax_beam","parallax_ricochet","phantom_thrust","flicker_cut"->"CRIT";
      case "darkheart_sweep","abyssal_exchange","soulbound_chain","bloodsbane_echo"->"PORTAL";
      case "stormbreaker_cloud"->"ELECTRIC_SPARK";
      case "blood_butcher_cleave","crimson_thread","flicker_afterimage"->"WITCH";
      default->"END_ROD";
    };
    int count=fx.equals("parallax_archer")?18:fx.equals("faultline_wave")?20:10;
    particle(world,at,particle,count,fx.equals("faultline_wave")?1.0:0.45);
    if(Set.of("phantom_thrust","parallax_beam","hailstorm_railshot","crescendo_blade").contains(fx))
      particle(world,at,"END_ROD",5,0.15);
  }
  private static boolean sprite(Object plugin,Object subject,Object world,Object where,String fx,int ticks){
    Object display=null;
    try{
      Class<?> displayClass=Class.forName("org.bukkit.entity.ItemDisplay");
      display=call(world,"spawn",where,displayClass);
      quiet(display,"setPersistent",false);
      quiet(display,"setGravity",false);
      quiet(display,"setInvulnerable",true);
      quiet(display,"setSilent",true);
      Object billboard=value("org.bukkit.entity.Display$Billboard","CENTER");
      call(display,"setBillboard",billboard);
      Object transform=value("org.bukkit.entity.ItemDisplay$ItemDisplayTransform","FIXED");
      call(display,"setItemDisplayTransform",transform);
      Object paper=value("org.bukkit.Material","PAPER");
      Object item=Class.forName("org.bukkit.inventory.ItemStack")
        .getConstructor(Class.forName("org.bukkit.Material")).newInstance(paper);
      Object meta=call(item,"getItemMeta");
      Object model=Class.forName("org.bukkit.NamespacedKey")
        .getConstructor(String.class,String.class).newInstance("howluma","fx_"+fx);
      call(meta,"setItemModel",model);
      quiet(meta,"setEnchantmentGlintOverride",Boolean.FALSE);
      call(item,"setItemMeta",meta);
      call(display,"setItemStack",item);
      // Flat display sprites remain modest in size, never gigantic voxel props.
      try{
        Object t=call(display,"getTransformation");Object scale=call(t,"getScale");
        float size=fx.equals("parallax_archer")?0.85f:fx.equals("hailstorm_railshot")?1.2f:0.65f;
        call(scale,"set",size,size,size);
        call(display,"setTransformation",t);
      }catch(Throwable ignored){}
      int life=Math.max(6,Math.min(ticks,90));Object live=display;
      Object scheduler=call(call(plugin,"getServer"),"getScheduler");
      // A short lived visual entity, never a hitbox or a new projectile.
      if(Set.of("hailstorm_railshot","parallax_beam","phantom_thrust").contains(fx)
         && quiet(subject,"getUniqueId")!=null){
        final Object[] task={null}; final int[] age={0};
        Runnable follow=()->{
          try{
            if(++age[0]>=life || Boolean.FALSE.equals(quiet(subject,"isValid"))){
              quiet(live,"remove");if(task[0]!=null)quiet(task[0],"cancel");return;
            }
            Object loc=quiet(subject,"getLocation");if(loc!=null)quiet(live,"teleport",loc);
          }catch(Throwable bad){quiet(live,"remove");if(task[0]!=null)quiet(task[0],"cancel");}
        };
        task[0]=call(scheduler,"runTaskTimer",plugin,follow,1L,2L);
      }else call(scheduler,"runTaskLater",plugin,(Runnable)()->quiet(live,"remove"),(long)life);
      return true;
    }catch(Throwable fail){
      if(display!=null)quiet(display,"remove");warn(plugin,fx,fail);return false;
    }
  }
  /** @return true if the effect was emitted (even when sprites are disabled). */
  public static boolean spawn(Object plugin,Object subject,String fx,int ticks){
    if(!EFFECTS.contains(fx)||plugin==null||subject==null)return false;
    try{
      Object location=call(subject,"getLocation"),world=call(subject,"getWorld");
      if(location==null||world==null)return false;
      effectParticles(world,location,fx);
      if(ticks>=12 && ICONS.contains(fx))sprite(plugin,subject,world,location,fx,ticks);
      return true;
    }catch(Throwable fail){warn(plugin,fx,fail);return false;}
  }
}
