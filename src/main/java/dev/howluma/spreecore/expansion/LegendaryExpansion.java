package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Spree 2.0.8 in-place extension. The existing JavaPlugin remains intact; the
 * plugin's onEnable calls install(Object) once after all legacy systems start.
 * Bukkit calls are resolved at runtime so this class does not ship API copies.
 * No async access to world, entities, or inventory.
 */
public final class LegendaryExpansion {
    private static LegendaryExpansion instance;
    private final Object plugin;
    private final Logger log;
    private final Map<UUID, Map<String,Long>> timeouts = new HashMap<>();
    private final Map<UUID, Shot> arrows = new HashMap<>();
    private final Map<UUID, UUID> controlledArrow = new HashMap<>();
    private final Map<UUID, Long> counterUntil = new HashMap<>();
    private final Map<UUID, Long> thrustUntil = new HashMap<>();
    private final Map<UUID, Long> breakneckUntil = new HashMap<>();
    private final Map<UUID, Long> waltzUntil = new HashMap<>();
    private final Map<UUID, Integer> waltzHits = new HashMap<>();
    private final Map<UUID, Long> quickdrawUntil = new HashMap<>();
    private final Map<UUID, Long> lastOtherHeld = new HashMap<>();
    private final Map<UUID, String> lastHeld = new HashMap<>();
    private final Map<UUID, ArrayDeque<Long>> staffHits = new HashMap<>();
    private final Map<UUID, Long> staffShield = new HashMap<>();
    private final Map<UUID, Double> staffShieldHealth = new HashMap<>();
    private final Map<UUID, Long> arcshiftArmed = new HashMap<>();
    private final Map<UUID, Long> crossfireArmed = new HashMap<>();
    private final Map<UUID, Long> lungeDisabledUntil = new HashMap<>();
    private final Map<UUID, Integer> dummyArrowSlots = new HashMap<>();
    private final Map<UUID, Long> lastSweetSpot = new HashMap<>();
    private final Map<UUID, Map<UUID,Long>> blindside = new HashMap<>();
    private final Map<UUID, Map<UUID,Long>> bladeVictims = new HashMap<>();
    private final Map<UUID, Integer> bladesLeft = new HashMap<>();
    private final Map<UUID, Map<UUID,Double>> finaleDamage = new HashMap<>();
    private final Map<UUID, Long> bladesUntil = new HashMap<>();
    private final Set<UUID> crossfireAlreadyChained = new HashSet<>();
    private Object listener, executor;
    // Both the native handler and the reflective extension can see an event.
    // Identity-based deduplication guarantees each skill fires only once.
    private final Set<Object> routedEvents = Collections.newSetFromMap(new WeakHashMap<>());
    private final Set<String> loggedEventFailures = new HashSet<>();
    private static final String[] IDS={"deadpoint","faultline","parallax","crescendo","flicker"};
    private static final String[] OLD_IDS={"tundra","butcherer","stormbreaker","aquafier","darkheart","hailstorm","bloodsbane"};
    private static final Map<String,String> TITLES=Map.of(
      "deadpoint","Deadpoint","faultline","Faultline","parallax","Parallax",
      "crescendo","Crescendo","flicker","Flicker");
    private static final Map<String,String> COLORS=Map.of(
      "deadpoint","&3","faultline","&b","parallax","&6",
      "crescendo","&e","flicker","&a");
    private int loreCycles;
    private LegendaryExpansion(Object plugin){
      this.plugin=plugin;Object l=maybe(plugin,"getLogger");log=l instanceof Logger?(Logger)l:Logger.getLogger("SpreeCore-LegendaryExpansion");
    }
    public static void install(Object plugin){
      if(instance!=null)return;
      LegendaryExpansion ext=new LegendaryExpansion(plugin);instance=ext;
      // Register the five new abilities FIRST. Optional visual modules must
      // never prevent an ability listener from installing.
      try { ext.register(); } catch(Throwable ex){ ext.log.log(java.util.logging.Level.SEVERE,"[Legendary Expansion] Event registration failed",ex); }
      try { ext.wrapCommand(); } catch(Throwable ex){ ext.log.log(java.util.logging.Level.WARNING,"[Legendary Expansion] Commands unavailable",ex); }
      try { ext.runTimer(10L,10L,ext::heartbeat); } catch(Throwable ex){ ext.log.log(java.util.logging.Level.WARNING,"[Legendary Expansion] Heartbeat unavailable",ex); }
      try { DarkheartEffects.install(plugin); } catch(Throwable ex){ ext.log.warning("[Darkheart] Visual bridge unavailable: "+ex); }
      try { HailstormVisuals.install(plugin); } catch(Throwable ex){ ext.log.warning("[Hailstorm] Visual bridge unavailable: "+ex); }
      ext.log.info("[SpreeCore] Native-routed legendary abilities enabled (five new, seven existing).");
    }
    /** Adapter for the original native LegendaryManager; null means an original legendary. */
    /** Native 27-slot browser: old seven on the middle row, five new on the bottom row. */
    public static int menuSlot(int index){return index<7?10+index:19+index-7;}
    public static int menuIndex(int slot){if(slot>=10&&slot<=16)return slot-10;if(slot>=19&&slot<=23)return 7+slot-19;return -1;}
    public static Object createForType(Object type,boolean test){
      if(instance==null||type==null)return null;
      try {
        Object field=type.getClass().getField("id").get(type);
        String id=String.valueOf(field);
        return instance.known(id)?instance.create(id,test):null;
      }catch(Throwable error){instance.log.warning("Native legendary creation failed: "+error);return null;}
    }
    /** Invoked in the original FinalLegendaries1868.swap listener. */
    public static boolean nativeSwap(Object event){
      LegendaryExpansion x=instance;if(x==null||event==null)return false;
      try{
        Object player=x.maybe(event,"getPlayer");if(player==null||!x.known(x.relic(x.main(player))))return false;
        if(x.routedEvents.add(event))x.swap(event);
        return true;
      }catch(Throwable error){x.eventFailure("native swap",error);return false;}
    }
    /** Invoked in the original FinalLegendaries1868.fire listener. */
    public static boolean nativeInteract(Object event){
      LegendaryExpansion x=instance;if(x==null||event==null)return false;
      try{
        Object player=x.maybe(event,"getPlayer");if(player==null||!x.known(x.relic(x.main(player))))return false;
        if(x.routedEvents.add(event))x.interact(event);
        return true;
      }catch(Throwable error){x.eventFailure("native interact",error);return false;}
    }
    /** Run melee abilities via the native LegendaryManager.damage listener. */
    public static boolean nativeDamage(Object event){
      LegendaryExpansion x=instance;if(x==null||event==null)return false;
      try{
        Object attacker=x.maybe(event,"getDamager");
        Object victim=x.maybe(event,"getEntity");
        boolean newAttack=x.player(attacker) && x.known(x.relic(x.main(attacker)));
        boolean parallaxArrow=attacker!=null && x.arrows.containsKey(x.id(attacker));
        boolean activeBarrier=x.player(victim) && x.staffShield.getOrDefault(x.id(victim),0L)>now();
        if(!newAttack&&!parallaxArrow&&!activeBarrier)return false;
        if(x.routedEvents.add(event))x.damage(event);
        // Keep the original manager's processing for legacy weapons when
        // only a Crescendo victim shield was involved.
        return newAttack||parallaxArrow;
      }catch(Throwable error){x.eventFailure("native damage",error);return false;}
    }
    /** Let Parallax pass through the native legendary bow listener. */
    public static boolean nativeShoot(Object event){
      LegendaryExpansion x=instance;if(x==null||event==null)return false;
      try{
        if(!"parallax".equals(x.relic(x.maybe(event,"getBow"))))return false;
        if(x.routedEvents.add(event))x.shoot(event);
        return true;
      }catch(Throwable error){x.eventFailure("native bow shot",error);return false;}
    }
    private void eventFailure(String category,Throwable error){
      String key=category+":"+error.getClass().getName()+":"+String.valueOf(error.getMessage());
      if(loggedEventFailures.add(key))log.log(java.util.logging.Level.WARNING,"[Legendary Expansion] "+category+" failed",error);
    }
    public static Object loreForType(Object type,boolean test){
      if(instance==null||type==null)return null;
      try {
        String id=String.valueOf(type.getClass().getField("id").get(type));
        return instance.known(id)?UnifiedLegendaryLore.render(id,0,test,instance.plugin):null;
      }catch(Throwable error){instance.log.warning("Native legendary lore failed: "+error);return null;}
    }
    /** Real legacy ability cooldowns call this method only after an active is used. */
    public static void legacyActivated(Object player,Object type){
      if(instance==null||type==null||player==null)return;
      try {String id=String.valueOf(type.getClass().getField("id").get(type));instance.legacyCast(player,id);}
      catch(Throwable e){instance.log.warning("Legacy active visual skipped: "+e);}
    }
    private void legacyCast(Object p,String type){
      String fx=switch(type){
        case "tundra"->"tundra_freeze";case "butcherer"->"blood_butcher_cleave";
        case "stormbreaker"->"stormbreaker_cloud";case "aquafier"->"aquifer_wave";
        case "darkheart"->"darkheart_sweep";case "hailstorm"->"hailstorm_frenzy";
        default->null;
      };
      if(fx==null)return;
      String snd=switch(type){
        case "tundra"->"howluma:ability.tundra";case "butcherer"->"howluma:ability.butcherer";
        case "stormbreaker"->"howluma:ability.stormbreaker";case "aquafier"->"howluma:ability.aquifer";
        case "darkheart"->"howluma:ability.darkheart";case "hailstorm"->"howluma:ability.hailstorm";
        default->"ENTITY_EXPERIENCE_ORB_PICKUP";
      };
      visual(p,fx,16);particle(p,"ENCHANT",18,.7,.6,.7);sound(p,snd,1.0f,1.0f);
    }
    /** Emitted by the native Hailstorm implementation for actual summoned ice bullets. */
    public static void hailstormFired(Object player){
      // The native shot's actual position is tracked by HailstormVisuals.
      // Do not spawn an unbound, stationary fake projectile here.
    }
    public static boolean bypassMace(Object event){
      LegendaryExpansion ext=instance;
      if(ext==null||event==null)return false;
      try {return "faultline".equals(ext.relic(ext.maybe(event,"getWeapon")))
        && ext.player(ext.maybe(event,"getEntity"));}catch(Throwable ignored){return false;}
    }
    public static boolean maceOverlayAllowed(Object player){
      LegendaryExpansion ext=instance;
      if(ext==null || player==null)return true;
      try {return !"faultline".equals(ext.relic(ext.main(player)));}catch(Throwable ignored){return true;}
    }
    public static void afterSmash(Object player){
      LegendaryExpansion ext=instance;
      if(ext!=null && !maceOverlayAllowed(player)) ext.maybe(player,"setCooldown",ext.material("MACE"),0);
    }
    /**
     * The original MenuManager builds the legendary browser using plain
     * Material icons, while SpreeVisualBridge only applies custom model data
     * for the original seven entries. Called after the original menu finish:
     * all twelve preview icons now receive their model via the SAME native
     * ModelData.legendary(ItemMeta, LegendaryType) used by real weapons.
     * Retains the menu's original name, click instructions and status lore.
     */
    public static void refreshLegendaryMenu(Object menu,Object viewer){
      LegendaryExpansion ext=instance;
      if(ext==null||viewer==null)return;
      try{
        Object view=ext.maybe(viewer,"getOpenInventory");
        String title=String.valueOf(ext.maybe(view,"getTitle"));
        if(!title.toLowerCase(Locale.ROOT).contains("legendaries"))return;
        Object inv=ext.maybe(view,"getTopInventory");
        if(inv==null||number(ext.maybe(inv,"getSize"))<22)return;
        Object enums=invokeStatic("dev.howluma.spreecore.LegendaryType","values");
        if(!(enums instanceof Object[] types))return;
        Object models=ext.call(ext.plugin,"models");
        for(int i=0;i<types.length;i++){
          int slot=10+i; // identical to native MenuManager.openLegendary.
          Object icon=ext.maybe(inv,"getItem",slot);
          if(icon==null)continue;
          String id=UnifiedLegendaryLore.idOf(types[i]);
          if(!UnifiedLegendaryLore.ids().contains(id))continue;
          Object meta=ext.call(icon,"getItemMeta");
          if(meta==null)continue;
          ext.call(models,"legendary",meta,types[i]);
          String model=switch(id){
            case "tundra"->"tundra_tanto";
            case "butcherer"->"blood_butcher";
            case "bloodsbane"->"bloods_bane";
            default->id;
          };
          ext.call(meta,"setItemModel",ext.key("howluma",model));
          UnifiedLegendaryLore.decorateNativeModel(meta,id);
          Object streaks=ext.call(ext.plugin,"streaks");
          Object level=ext.call(streaks,"streak",viewer);
          int spree=level instanceof Number?((Number)level).intValue():0;
          Object oldLore=ext.maybe(meta,"getLore");
          List<String> preview=UnifiedLegendaryLore.menuPreview(id,spree,ext.plugin,
             oldLore instanceof List<?>?((List<?>)oldLore).stream().map(String::valueOf).toList():null);
          ext.call(meta,"setLore",preview);
          ext.call(icon,"setItemMeta",meta);
          ext.call(inv,"setItem",slot,icon);
        }
      }catch(Throwable err){ext.log.warning("[Legendary Expansion] Menu model setup failed: "+err);}
    }

    public static void shutdown(Object plugin){
      if(instance!=null){ DarkheartEffects.shutdown();HailstormVisuals.shutdown();instance.arrows.clear();instance.timeouts.clear();instance=null; }
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private void register() throws Exception{
      Class<?> listenerType=Class.forName("org.bukkit.event.Listener");
      Class<?> execType=Class.forName("org.bukkit.plugin.EventExecutor");
      listener=Proxy.newProxyInstance(listenerType.getClassLoader(),new Class<?>[]{listenerType},(p,m,a)->objectMethod(p,m,a));
      executor=Proxy.newProxyInstance(execType.getClassLoader(),new Class<?>[]{execType},(p,m,a)->{
        if(m.getName().equals("execute") && a!=null && a.length==2){
          try { handle(a[1]); }catch(Throwable err){eventFailure(a[1].getClass().getSimpleName(),err);}
        }
        return null;
      });
      Object manager=invokeStatic("org.bukkit.Bukkit","getPluginManager");
      Class<?> priorityType=Class.forName("org.bukkit.event.EventPriority");
      Object priority=Enum.valueOf((Class<? extends Enum>)priorityType.asSubclass(Enum.class),"HIGHEST");
      String[] events={"org.bukkit.event.player.PlayerSwapHandItemsEvent", "org.bukkit.event.player.PlayerInteractEvent",
          "org.bukkit.event.player.PlayerItemHeldEvent", "org.bukkit.event.entity.EntityDamageByEntityEvent",
          "org.bukkit.event.entity.EntityShootBowEvent", "org.bukkit.event.entity.ProjectileHitEvent",
          "org.bukkit.event.entity.ProjectileLaunchEvent",
          "org.bukkit.event.inventory.InventoryClickEvent", "org.bukkit.event.inventory.InventoryDragEvent",
          "org.bukkit.event.player.PlayerDropItemEvent", "org.bukkit.event.entity.PlayerDeathEvent",
          "org.bukkit.event.player.PlayerJoinEvent", "org.bukkit.event.player.PlayerQuitEvent",
          "org.bukkit.event.inventory.InventoryOpenEvent", "org.bukkit.event.entity.EntityPickupItemEvent",
          "org.bukkit.event.inventory.InventoryCreativeEvent",
          "org.bukkit.event.inventory.InventoryMoveItemEvent",
          "org.bukkit.event.inventory.InventoryPickupItemEvent",
          "org.bukkit.event.player.PlayerInteractEntityEvent",
          "org.bukkit.event.player.PlayerInteractAtEntityEvent",
          "org.bukkit.event.player.PlayerArmorStandManipulateEvent"};
      for(String event:events){
        try {
          Class<?> eventType=Class.forName(event);
          call(manager,"registerEvent",eventType,listener,priority,executor,plugin,false);
        } catch(ClassNotFoundException unavailable){
          log.info("[Legendary Expansion] Optional event unavailable: " + event);
        } catch(Throwable failure){
          eventFailure("register "+event,failure);
        }
      }
    }
    private Object objectMethod(Object p,Method m,Object[] a){
      return switch(m.getName()){
        case "hashCode"->System.identityHashCode(p);
        case "equals"->p==a[0];
        case "toString"->"SpreeLegendaryListener";
        default->null;
      };
    }
    private void wrapCommand(){
      try {
        Object command=call(plugin,"getCommand","legendary");if(command==null)return;
        Object previous=call(command,"getExecutor");
        Class<?> commandType=Class.forName("org.bukkit.command.CommandExecutor");
        Object delegate=Proxy.newProxyInstance(commandType.getClassLoader(),new Class[]{commandType},(p,m,a)->{
          if(m.getName().equals("onCommand") && a!=null && a.length==4){
            String[] arguments=(String[])a[3];
            if(arguments.length>=2 && "previewfx".equalsIgnoreCase(arguments[0])){
              Object sender=a[0];
              if(!Boolean.TRUE.equals(maybe(sender,"hasPermission","spree.admin"))){send(sender,"&cAdmin only.");return true;}
              String effect=arguments[1].toLowerCase(Locale.ROOT);
              if(effect.equals("list")){
                send(sender,"&bAbility effects: &f"+String.join(", ",new TreeSet<>(AbilityModelRenderer.EFFECTS)));
                return true;
              }
              if(!AbilityModelRenderer.EFFECTS.contains(effect)){
                send(sender,"&cUnknown effect. Run /legendary previewfx list.");return true;
              }
              if(!player(sender))return true;
              Object eye=call(sender,"getEyeLocation");
              Object facing=call(eye,"getDirection");call(facing,"multiply",3.0);
              Object spot=call(call(eye,"clone"),"add",facing);
              boolean visible=AbilityModelRenderer.spawn(plugin,atLocation(call(sender,"getWorld"),spot),effect,45);
              send(sender,visible?"&aFX preview: &f"+effect:"&cFX failed. Check console for [Legendary FX].");
              return true;
            }
            if(arguments.length>=2 && ("give".equalsIgnoreCase(arguments[0])||"test".equalsIgnoreCase(arguments[0]))) {
              String id=arguments[1].toLowerCase(Locale.ROOT).replace("_","").replace("-","");
              if(TITLES.containsKey(id)){
                Object sender=a[0];
                if(!Boolean.TRUE.equals(call(sender,"hasPermission","spree.legendary.give"))){send(sender,"&cYou cannot give legendaries.");return true;}
                Object target=player(sender)?sender:null;
                if(arguments.length>2){Object server=call(plugin,"getServer");target=maybe(server,"getPlayer",arguments[2]);}
                if(target==null){send(sender,"&cSpecify an online player: /legendary give "+id+" <player>");return true;}
                Object stack=create(id,"test".equalsIgnoreCase(arguments[0]));
                Object stacks=Array.newInstance(Class.forName("org.bukkit.inventory.ItemStack"),1);
                Array.set(stacks,0,stack);
                @SuppressWarnings("unchecked") Map<Integer,Object> leftovers=(Map<Integer,Object>)call(call(target,"getInventory"),"addItem",stacks);
                if(leftovers!=null && !leftovers.isEmpty())for(Object left:leftovers.values())call(call(target,"getWorld"),"dropItemNaturally",call(target,"getLocation"),left);
                send(sender,"&aGiven "+TITLES.get(id)+" to "+call(target,"getName")+".");
                return true;
              }
            }
            return call(previous,"onCommand",a[0],a[1],a[2],a[3]);
          }
          return null;
        });
        call(command,"setExecutor",delegate);
      }catch(Throwable err){log.warning("[Legendary Expansion] /legendary command extension disabled: "+err);}
    }
    private static long now(){return System.currentTimeMillis();}
    private UUID id(Object p){return (UUID)call(p,"getUniqueId");}
    private Object main(Object p){return call(call(p,"getInventory"),"getItemInMainHand");}
    private Object meta(Object stack){return stack==null?null:maybe(stack,"getItemMeta");}
    private String relic(Object stack){
      Object m=meta(stack);if(m==null)return "";
      Object data=maybe(m,"getPersistentDataContainer");if(data==null)return "";
      Object val=maybe(data,"get",key("spreecore","relic"),pdcType("STRING"));
      return val instanceof String?(String)val:"";
    }
    private boolean known(String relic){return TITLES.containsKey(relic);}
    private boolean player(Object entity){
      try {return Class.forName("org.bukkit.entity.Player").isInstance(entity);}catch(Exception e){return false;}
    }
    private boolean unlocked(Object player,int tier){
      if(testCopy(main(player)))return true;
      Object streakManager=call(plugin,"streaks");
      Object level=call(streakManager,"streak",player);
      if(!(level instanceof Number))throw new IllegalStateException("Native SpreeCore streak unavailable");
      return ((Number)level).intValue()>=tier;
    }
    private boolean testCopy(Object stack){
      Object m=meta(stack);if(m==null)return false;
      Object v=maybe(call(m,"getPersistentDataContainer"),"get",key("spreecore","test_copy"),pdcType("BYTE"));
      return v instanceof Number && ((Number)v).byteValue()!=0;
    }
    private boolean ready(Object p,String k){
      return timeouts.getOrDefault(id(p),Map.of()).getOrDefault(k,0L)<=now();
    }
    private void cooldown(Object p,String k,double seconds){timeouts.computeIfAbsent(id(p),a->new HashMap<>()).put(k,now()+(long)(seconds*1000));}
    private void reduceCooldown(Object p,String k,long millis){
      Map<String,Long> m=timeouts.get(id(p));if(m!=null)m.put(k,Math.max(now(),m.getOrDefault(k,now())-millis));
    }
    private void handle(Object event){
      // Storage restrictions must not suppress combat events if another
      // plugin presents an unusual inventory or display-entity event.
      try{LegendaryStorageGuard.handle(event,plugin);}
      catch(Throwable failure){eventFailure("storage "+event.getClass().getSimpleName(),failure);}
      String name=event.getClass().getSimpleName();
      switch(name){
        case "PlayerSwapHandItemsEvent"->{if(routedEvents.add(event))swap(event);}
        case "PlayerInteractEvent"->{if(routedEvents.add(event))interact(event);}
        case "PlayerItemHeldEvent"->held(event);
        case "EntityDamageByEntityEvent"->{if(routedEvents.add(event))damage(event);}
        case "EntityShootBowEvent"->{if(routedEvents.add(event))shoot(event);}
        case "ProjectileHitEvent"->impact(event);
        case "ProjectileLaunchEvent"->projectileLaunch(event);
        case "InventoryClickEvent"->{virtualAmmoClick(event);scheduleLoreFromEvent(event); }
        case "InventoryDragEvent"->{virtualAmmoDrag(event);scheduleLoreFromEvent(event); }
        case "PlayerDropItemEvent"->virtualAmmoDrop(event);
        case "PlayerDeathEvent"->virtualAmmoDeath(event);
        case "PlayerJoinEvent"->runLater(3,()->{
          Object p=maybe(event,"getPlayer");if(p!=null){purgeVirtualAmmo(p);sync(p);
            UnifiedLegendaryLore.refreshPlayer(p,plugin,true);}
        });
        case "InventoryOpenEvent"->scheduleLoreFromEvent(event);
        case "EntityPickupItemEvent"->scheduleLoreFromEvent(event);
        case "PlayerQuitEvent"->{Object p=call(event,"getPlayer");UUID u=id(p);removeAmmo(p);controlledArrow.remove(u);}
      }
    }
    private void scheduleLoreFromEvent(Object event){
      Object p=maybe(event,"getWhoClicked");
      if(p==null)p=maybe(event,"getPlayer");
      if(p==null)p=maybe(event,"getEntity");
      if(p==null||!player(p))return;
      final Object target=p;
      runLater(2L,()->UnifiedLegendaryLore.refreshPlayer(target,plugin,true));
    }
    /** Use the same action-bar feedback as the original legendary manager.
     * Command senders that are not players still receive normal chat. */
    private void send(Object receiver,String message){
      if(player(receiver)){
        try{invokeStatic("dev.howluma.spreecore.Text","action",receiver,message);return;}
        catch(Throwable ignored){}
      }
      maybe(receiver,"sendMessage",colors(message));
    }
    private static String colors(String s){return s.replace('&','\u00a7');}
    private static String loreLine(String raw){
      try{return (String)invokeStatic("dev.howluma.spreecore.LegendaryNamePalette","loreLine",raw);}
      catch(Throwable ignored){return colors(raw);}
    }
    private void sound(Object subject,String name,float vol,float pitch){
      try{
        Object w=call(subject,"getWorld"),location=call(subject,"getLocation");
        if(name.indexOf(':')>=0){call(w,"playSound",location,name,vol,pitch);return;}
        Object snd=Enum.valueOf((Class)Class.forName("org.bukkit.Sound").asSubclass(Enum.class),name);
        call(w,"playSound",location,snd,vol,pitch);
      }catch(Throwable ignored){}
    }
    private void particle(Object subject,String name,int count,double x,double y,double z){
      try {
        Object effect=Enum.valueOf((Class)Class.forName("org.bukkit.Particle").asSubclass(Enum.class),name);
        call(call(subject,"getWorld"),"spawnParticle",effect,call(subject,"getLocation"),count,x,y,z);
      }catch(Throwable ignored){}
    }
    private void visual(Object at,String model,int lifetime){
      // Animated, oriented 3D model renderer. Never misreport a particle as
      // the promised custom mesh; failures are logged with the model ID.
      AbilityModelRenderer.spawn(plugin,at,model,lifetime);
    }
    private Object vector(Object p){return call(call(p,"getLocation"),"getDirection");}
    private Object normalize(Object v){return call(v,"normalize");}
    private Object vec(Object p,double multiply){return call(normalize(vector(p)),"multiply",multiply);}
    private Object add(Object at,double x,double y,double z){
      Object loc=call(call(at,"getLocation"),"clone");return call(loc,"add",x,y,z);
    }
    private Object atLocation(Object world,Object location){
      // particle/display adapter with location as its "getLocation" fallback.
      return new At(world,location);
    }
    private record At(Object world,Object location){public Object getWorld(){return world;}public Object getLocation(){return location;}}
    private void display(Object world,Object location,String fx,int lifespan){visual(atLocation(world,location),fx,lifespan);}
    private double distance(Object a,Object b){
      if(a==null||b==null)return 1e6;
      Object aw=maybe(a,"getWorld"),bw=maybe(b,"getWorld");if(aw!=null && bw!=null && !aw.equals(bw))return 1e6;
      Object al=maybe(a,"getLocation");Object bl=maybe(b,"getLocation");
      if(al==null||bl==null)return 1e6;
      Object dist=maybe(al,"distance",bl);return dist instanceof Number?((Number)dist).doubleValue():1e6;
    }
    private double distanceLocation(Object loc,Object target){
      Object t=call(target,"getLocation");Object d=maybe(loc,"distance",t);
      return d instanceof Number?((Number)d).doubleValue():1e6;
    }
    private Collection<?> players(Object world){Object ps=maybe(world,"getPlayers");return ps instanceof Collection<?> c?c:List.of();}
    private void timer(long delay,Runnable task){runLater(delay,task);}
    private void runLater(long ticks,Runnable run){
      Object sched=call(call(plugin,"getServer"),"getScheduler");call(sched,"runTaskLater",plugin,run,ticks);
    }
    private void runTimer(long delay,long period,Runnable run){
      Object sched=call(call(plugin,"getServer"),"getScheduler");call(sched,"runTaskTimer",plugin,run,delay,period);
    }
    private void heartbeat(){
      try{
        boolean updateLore=(++loreCycles%2)==0;
        Object online=call(call(plugin,"getServer"),"getOnlinePlayers");if(!(online instanceof Collection<?> ps))return;
        for(Object p:ps){
          String r=relic(main(p));
          if("parallax".equals(r))maintainAmmo(p);else removeAmmo(p);
          if(!"flicker".equals(r))lastOtherHeld.putIfAbsent(id(p),now());
          if("deadpoint".equals(r))syncLunge(p);
          if("faultline".equals(r)){syncWindBurst(p);afterSmash(p);}

          if("flicker".equals(r))syncWaltz(p);
          if(now()>bladesUntil.getOrDefault(id(p),0L))bladesLeft.remove(id(p));
          if(updateLore)UnifiedLegendaryLore.refreshPlayer(p,plugin,false);
        }
        for(Shot s:new ArrayList<>(arrows.values())){
          if(now()-s.start>9000){arrows.remove(s.arrow);continue;}
          Object entity=entityById(s.owner,s.arrow);if(entity!=null){
            if(s.crossfire)visual(entity,"parallax_beam",2);else particle(entity,"CRIT",2,.08,.08,.08);
          }
        }
      }catch(Throwable error){log.warning("[Legendary Expansion] Heartbeat: "+error);}
    }
    private void sync(Object p){String r=relic(main(p));if("deadpoint".equals(r))syncLunge(p);if("faultline".equals(r))syncWindBurst(p);if("parallax".equals(r))maintainAmmo(p);}
    private Object entityById(Object p,UUID entityId){
      Object world=call(p,"getWorld");return maybe(world,"getEntity",entityId);
    }
    private Object pdcType(String name){return staticField("org.bukkit.persistence.PersistentDataType",name);}
    private Object key(String ns,String name){
      try {
        Class<?> cls=Class.forName("org.bukkit.NamespacedKey");
        for(Constructor<?> c:cls.getConstructors()){
          Class<?>[] t=c.getParameterTypes();if(t.length==2 && t[0]==String.class && t[1]==String.class)return c.newInstance(ns,name);
          if(t.length==2 && t[1]==String.class && t[0].isInstance(plugin) && ns.equalsIgnoreCase("spreecore"))return c.newInstance(plugin,name);
        }
      }catch(Throwable error){throw new IllegalStateException("Cannot create NamespacedKey "+name,error);}
      throw new IllegalStateException("No NamespacedKey constructor");
    }
    private static Object staticField(String className,String field){
      try{return Class.forName(className).getField(field).get(null);}catch(Throwable ex){return null;}
    }
    private static Object invokeStatic(String cl,String method,Object... args){
      try{return reflect(Class.forName(cl),null,method,args);}catch(Exception e){throw new IllegalStateException(cl+"."+method,e);}
    }
    private static Object call(Object target,String name,Object... args){
      if(target==null)throw new IllegalStateException("Null target calling "+name);
      try{return reflect(target.getClass(),target,name,args);}catch(Exception ex){throw new IllegalStateException(target.getClass().getName()+"."+name,ex);}
    }
    private static Object maybe(Object target,String name,Object... args){
      try{return target==null?null:reflect(target.getClass(),target,name,args);}catch(Throwable ignored){return null;}
    }
    private static Object reflect(Class<?> cls,Object target,String name,Object... args) throws Exception {
      return target==null ? PublicBukkitMethods.staticCall(cls,name,args)
                          : PublicBukkitMethods.call(target,name,args);
    }
    private static Object newItem(String material){
      try {
        Object mat=Enum.valueOf((Class)Class.forName("org.bukkit.Material").asSubclass(Enum.class),material);
        Class<?> cls=Class.forName("org.bukkit.inventory.ItemStack");
        return cls.getConstructor(Class.forName("org.bukkit.Material")).newInstance(mat);
      }catch(Exception e){throw new IllegalStateException("ItemStack "+material,e);}
    }
    private Object material(String name){
      try {return Enum.valueOf((Class)Class.forName("org.bukkit.Material").asSubclass(Enum.class),name);}catch(Throwable e){return null;}
    }
    private Object enchant(String name){
      Object e=staticField("org.bukkit.enchantments.Enchantment",name);
      if(e!=null)return e;
      return invokeStatic("org.bukkit.enchantments.Enchantment","getByKey",key("minecraft",name.toLowerCase(Locale.ROOT)));
    }
    private void addEnchant(Object stack,String name,int level){Object e=enchant(name);if(e!=null)call(stack,"addUnsafeEnchantment",e,level);}
    private void removeEnchant(Object stack,String name){Object e=enchant(name);if(e!=null)maybe(stack,"removeEnchantment",e);}
    private void putPdc(Object meta,String name,String value){call(call(meta,"getPersistentDataContainer"),"set",key("spreecore",name),pdcType("STRING"),value);}
    private void attributes(Object m,double damage,double speed){
      try {
        Class<?> att=Class.forName("org.bukkit.attribute.Attribute");
        Object dmg=staticField(att.getName(),"ATTACK_DAMAGE"),spd=staticField(att.getName(),"ATTACK_SPEED");
        if(dmg==null)dmg=staticField(att.getName(),"GENERIC_ATTACK_DAMAGE");
        if(spd==null)spd=staticField(att.getName(),"GENERIC_ATTACK_SPEED");
        if(dmg==null||spd==null)throw new IllegalStateException("Missing attack attributes");
        Class<?> modifier=Class.forName("org.bukkit.attribute.AttributeModifier");
        Class<?> op=Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
        Class<?> group=Class.forName("org.bukkit.inventory.EquipmentSlotGroup");
        Object add=Enum.valueOf((Class)op.asSubclass(Enum.class),"ADD_NUMBER");
        Object main=staticField(group.getName(),"MAINHAND");
        if(main==null)main=staticField(group.getName(),"HAND");
        Constructor<?> ctor=modifier.getConstructor(Class.forName("org.bukkit.NamespacedKey"),double.class,op,group);
        Object a=ctor.newInstance(key("spreecore","expansion_damage"),damage-1,add,main);
        Object b=ctor.newInstance(key("spreecore","expansion_speed"),speed-4,add,main);
        call(m,"addAttributeModifier",dmg,a);call(m,"addAttributeModifier",spd,b);
      }catch(Throwable e){log.warning("[Legendary Expansion] Attribute setup failed: "+e);}
    }
    private Object create(String id,boolean test){
      String material=switch(id){
        case "deadpoint"->"COPPER_SPEAR";case "faultline"->"MACE";
        case "parallax"->"BOW";case "crescendo","flicker"->"COPPER_SWORD";
        default->"STICK";
      };
      Object stack=newItem(material);
      if(!id.equals("parallax")){addEnchant(stack,"UNBREAKING",3);addEnchant(stack,"MENDING",1);}
      if(id.equals("crescendo"))addEnchant(stack,"SHARPNESS",4);
      if(id.equals("deadpoint") || id.equals("flicker"))addEnchant(stack,"SHARPNESS",5);
      if(id.equals("faultline"))addEnchant(stack,"DENSITY",2);
      if(id.equals("deadpoint"))addEnchant(stack,"LUNGE",3);
      Object m=call(stack,"getItemMeta");
      Object gradientName=invokeStatic("dev.howluma.spreecore.LegendaryNamePalette","nameForId",id);
      call(m,"setDisplayName",gradientName instanceof String?gradientName:colors(COLORS.get(id)+"&l"+TITLES.get(id)));
      call(m,"setLore",lore(id,test));
      Object nativeType=invokeStatic("dev.howluma.spreecore.LegendaryType","byId",id);
      if(nativeType==null)throw new IllegalStateException("Missing native LegendaryType: "+id);
      call(call(plugin,"models"),"legendary",m,nativeType);
      call(m,"setItemModel",key("howluma",id));
      putPdc(m,"relic",id);
      if(test)call(call(m,"getPersistentDataContainer"),"set",key("spreecore","test_copy"),pdcType("BYTE"),Byte.valueOf((byte)1));
      if(id.equals("deadpoint"))attributes(m,8,1.0);
      if(id.equals("flicker"))attributes(m,6,2.0);
      // Copper sword appearance without losing Sharpness IV Netherite sword damage.
      if(id.equals("crescendo"))attributes(m,8,1.6);
      call(stack,"setItemMeta",m);
      UnifiedLegendaryLore.refreshItem(stack,0,plugin);
      return stack;
    }
    private List<String> lore(String id,boolean test){return lore(id,test,0);}
    private List<String> lore(String id,boolean test,int streak){
      return UnifiedLegendaryLore.render(id,streak,test,plugin);
    }
    private void refreshLore(Object player,String relic){
      UnifiedLegendaryLore.refreshPlayer(player,plugin,false);
    }
    public static List<String> normalizeLegacyLore(List<String> original){
      return UnifiedLegendaryLore.fromLegacy(original);
    }

    private boolean cancelled(Object e){return Boolean.TRUE.equals(maybe(e,"isCancelled"));}
    private void cancel(Object e){maybe(e,"setCancelled",true);}
    private static double number(Object n){return n instanceof Number?((Number)n).doubleValue():0;}
    private void damageTo(Object e,double targetFinal){
      // Probe Bukkit's actual final-damage calculation rather than inferring armor,
      // enchantment, and resistance mitigations from raw damage.
      if(targetFinal<0)return;
      double current=Math.max(.01,number(maybe(e,"getDamage")));
      double finalNow=number(maybe(e,"getFinalDamage"));
      if(finalNow<=0 && targetFinal>0)return;
      double lo=0,hi=current;
      if(finalNow<targetFinal){
        for(int i=0;i<9 && hi<512;i++){
          hi=Math.min(512,hi*1.7+1);call(e,"setDamage",hi);
          if(number(maybe(e,"getFinalDamage"))>=targetFinal)break;
        }
      }
      for(int i=0;i<16;i++){
        double mid=(lo+hi)/2;call(e,"setDamage",mid);
        if(number(maybe(e,"getFinalDamage"))>targetFinal)hi=mid;
        else lo=mid;
      }
      call(e,"setDamage",lo);
    }
    private void capFinal(Object e,double maximum){
      double actual=number(maybe(e,"getFinalDamage"));
      if(actual>maximum)damageTo(e,maximum);
    }
    private void meleeBonus(Object e,double bonus){
      // Armor/Protection still reduce this bonus because it is added to base event damage.
      double original=number(call(e,"getDamage"));call(e,"setDamage",original+bonus);
    }
    private void swap(Object e){
      // Other item-management listeners may already have cancelled the F
      // key swap. This is still an ability activation, not an item transfer.
      Object p=call(e,"getPlayer");String relic=relic(main(p));if(!known(relic))return;
      cancel(e);
      if(Boolean.TRUE.equals(call(p,"isSneaking")))ultimate(p,relic);
      else active(p,relic);
    }
    private void active(Object p,String relic){
      switch(relic){
        case "deadpoint"->{
          if(!unlocked(p,3)){send(p,"&7Riposte unlocks at spree 3.");return;}
          if(!ready(p,"riposte")){send(p,"&7Riposte is recharging.");return;}
          cooldown(p,"riposte",22);
          counterUntil.put(id(p),now()+1250);
          sound(p,"howluma:ability.deadpoint",1.2f,.9f);particle(p,"ENCHANT",14,.35,.7,.35);
          visual(p,"phantom_thrust",8);send(p,"&3Riposte armed! &7Parry the next hit.");
        }
        case "faultline"->{
          if(!unlocked(p,3)){send(p,"&7Upheaval unlocks at spree 3.");return;}
          if(!ready(p,"upheaval")){send(p,"&7Upheaval is recharging.");return;}
          cooldown(p,"upheaval",22);faultlineUpheaval(p);
        }
        case "parallax"->{
          if(!unlocked(p,3)){send(p,"&7Arcshift unlocks at spree 3.");return;}
          UUID arrow=controlledArrow.get(id(p));
          if(arrow!=null){
            Shot s=arrows.get(arrow);Object entity=entityById(p,arrow);
            if(s!=null && entity!=null && !s.redirected){
              Object velocity=call(entity,"getVelocity");double speed=number(call(velocity,"length"));
              call(entity,"setVelocity",vec(p,Math.max(1.4,speed)));s.redirected=true;
              sound(p,"ENTITY_ILLUSIONER_CAST_SPELL",.8f,1.6f);
              visual(entity,"parallax_ricochet",6);controlledArrow.remove(id(p));
            }
          }else if(ready(p,"arcshift")){
            arcshiftArmed.put(id(p),now()+15000);send(p,"&6Arcshift armed &7- redirect with F after the shot.");
            sound(p,"BLOCK_AMETHYST_BLOCK_CHIME",.8f,1.5f);
          }else send(p,"&7Arcshift is recharging.");
        }
        case "crescendo"->{
          if(bladesLeft.getOrDefault(id(p),0)>0 && now()<bladesUntil.getOrDefault(id(p),0L)){
            fireBlade(p);return;
          }
          if(!unlocked(p,3)){send(p,"&7Runebreak unlocks at spree 3.");return;}
          if(!ready(p,"runebreak")){send(p,"&7Runebreak is recharging.");return;}
          cooldown(p,"runebreak",16);
          sweep(p,12,1.55,4.0,"crescendo_slash","howluma:ability.crescendo");
        }
        case "flicker"->{
          if(!unlocked(p,3)){send(p,"&7Feintstep unlocks at spree 3.");return;}
          if(!ready(p,"feintstep")){send(p,"&7Feintstep is recharging.");return;}
          cooldown(p,"feintstep",18);feintstep(p);
        }
      }
    }
    private void ultimate(Object p,String relic){
      if(!unlocked(p,7)){send(p,"&7This signature ability unlocks at spree 7.");return;}
      switch(relic){
        case "deadpoint"->{
          if(!ready(p,"breakneck"))return;
          cooldown(p,"breakneck",45);breakneckUntil.put(id(p),now()+850);
          Object v=vec(p,2.45);maybe(v,"setY",.11);
          call(p,"setVelocity",v);
          sound(p,"howluma:ability.deadpoint_dash",1.4f,1.0f);
          visual(p,"deadpoint_dash",10);particle(p,"CLOUD",25,.6,.2,.6);
          for(int trail=1;trail<=5;trail++)runLater(trail*2,()->{
            if(breakneckUntil.getOrDefault(id(p),0L)>now())visual(p,"deadpoint_dash",6);
          });
        }
        case "faultline"->{
          if(!ready(p,"earthsplitter"))return;
          cooldown(p,"earthsplitter",60);
          Set<UUID> hit=new HashSet<>();
          sound(p,"howluma:ability.faultline",1.7f,1.0f);
          for(int i=1;i<=3;i++){
            int wave=i;runLater(i*8,()->{
              Object world=call(p,"getWorld"),look=vector(p),loc=call(p,"getLocation");
              double x=number(call(look,"getX")),z=number(call(look,"getZ"));double len=Math.max(.001,Math.hypot(x,z));
              Object center=call(call(loc,"clone"),"add",x/len*wave*3,0.25,z/len*wave*3);
              display(world,center,"faultline_wave",12);
              for(Object v:players(world))if(!id(v).equals(id(p))&&distanceLocation(center,v)<2+wave*.4){
                if(hit.add(id(v))){hurt(p,v,4);launch(v,0,.8,0);}
              }
            });
          }
        }
        case "parallax"->{
          if(!ready(p,"crossfire"))return;
          cooldown(p,"crossfire",60);crossfireArmed.put(id(p),now()+15000);
          sound(p,"howluma:ability.parallax",1.0f,1.0f);
          send(p,"&6Crossfire armed! &7Your next arrow merges with two spectral archers.");
          conjureArchers(p);
        }
        case "crescendo"->{
          if(!ready(p,"grandfinale"))return;
          cooldown(p,"grandfinale",55);bladesLeft.put(id(p),3);bladesUntil.put(id(p),now()+6000);finaleDamage.remove(id(p));
          send(p,"&eGrand Finale! &7Press F to fire each summoned blade.");
          sound(p,"howluma:ability.crescendo",1.5f,.85f);
          conjureBlades(p);
        }
        case "flicker"->{
          if(!ready(p,"bladewaltz"))return;
          cooldown(p,"bladewaltz",50);waltzUntil.put(id(p),now()+6000);
          waltzHits.put(id(p),0);waltzBoost(p,true);
          sound(p,"howluma:ability.flicker",1.2f,1.0f);
          visual(p,"flicker_cut",12);send(p,"&aBlade Waltz! &7Three empowered strikes for 6 seconds.");
          runLater(121,()->{waltzBoost(p,false);waltzUntil.remove(id(p));waltzHits.remove(id(p));});
        }
      }
    }
    private void damage(Object e){
      if(cancelled(e))return;
      Object victim=call(e,"getEntity"),damager=call(e,"getDamager");
      if(player(victim)){
        UUID target=id(victim);
        if(counterUntil.getOrDefault(target,0L)>now() && player(damager)){
          call(e,"setDamage",number(call(e,"getDamage"))*.5);
          counterUntil.remove(target);thrustUntil.put(target,now()+5000);
          sound(victim,"ITEM_SHIELD_BLOCK",1.2f,.85f);
          visual(victim,"phantom_thrust",10);send(victim,"&3Phantom Thrust ready &7- jab within 5 seconds.");
        }
        if(staffShield.getOrDefault(target,0L)>now() && staffShieldHealth.getOrDefault(target,0.)>0){
          double actual=number(call(e,"getFinalDamage")), ward=staffShieldHealth.getOrDefault(target,0.);
          double absorbed=Math.min(actual,ward);staffShieldHealth.put(target,ward-absorbed);
          if(actual>0)damageTo(e,actual-absorbed);
          sound(victim,"BLOCK_AMETHYST_BLOCK_BREAK",.9f,1.2f);
          if(ward<=absorbed)staffShield.remove(target);
        }
      }
      if(!player(damager)){
        Shot shot=arrows.get(id(damager));
        if(shot!=null && player(victim)){
          double desired=6*Math.max(.2,shot.force);
          if(shot.crossfire)desired=8.0;
          if(shot.bounced||shot.redirected){
            if(unlocked(shot.owner,5)){
              desired+=2;
              reduceCooldown(shot.owner,"arcshift",5000);
              sound(shot.owner,"BLOCK_AMETHYST_BLOCK_CHIME",1.0f,1.5f);
            }
          }
          damageTo(e,desired);
          if(shot.crossfire&&!crossfireAlreadyChained.contains(shot.arrow)){
            crossfireAlreadyChained.add(shot.arrow);
            Object p=shot.owner;
            runLater(1,()->chain(p,victim,3));
          }
        }
        return;
      }
      String relic=relic(main(damager));
      if(!known(relic)){
        legacyImpact(damager,victim,relic);return;
      }
      if("faultline".equals(relic))capFinal(e,8);
      if("deadpoint".equals(relic)){
        // Spear jabs that actually connect must also trigger the armed
        // Phantom Thrust, not only left-clicks that missed the opponent.
        UUID wielder=id(damager);
        if(thrustUntil.getOrDefault(wielder,0L)>now()){
          thrustUntil.remove(wielder);phantomThrust(damager);
        }
        if(breakneckUntil.getOrDefault(id(damager),0L)>now())capFinal(e,14);
        if(unlocked(damager,5)&&!Boolean.TRUE.equals(maybe(damager,"isHandRaised"))&&distance(damager,victim)>3.55){
          meleeBonus(e,number(call(e,"getDamage"))*.20);
          if(now()-lastSweetSpot.getOrDefault(id(damager),0L)>3000){
            reduceCooldown(damager,"lunge",2000);lastSweetSpot.put(id(damager),now());
          }
          sound(damager,"ENTITY_PLAYER_ATTACK_CRIT",.8f,1.7f);
        }
      }else if("crescendo".equals(relic)){
        if(Boolean.TRUE.equals(generatedAttack.get(id(damager))))return;
        staffStrike(damager,victim);
      }else if("flicker".equals(relic)){
        flickerStrike(damager,victim,e);
      }
    }
    private void legacyImpact(Object attacker,Object victim,String relic){
      String fx=switch(relic){
        case "tundra"->"tundra_freeze";case "butcherer"->"blood_butcher_cleave";
        case "stormbreaker"->"stormbreaker_cloud";case "aquafier"->"aquifer_wave";
        case "darkheart"->"darkheart_sweep";case "bloodsbane"->"bloodsbane_echo";
        default->null;
      };
      if(fx==null||!ready(attacker,"legacy_hit_"+relic))return;
      cooldown(attacker,"legacy_hit_"+relic,1.8);
      visual(victim,fx,9);
      if(relic.equals("bloodsbane")){
        sound(victim,"howluma:ability.bloodsbane",.55f,1.2f);
      }
    }
    private void projectileLaunch(Object e){
      try{
        Object projectile=call(e,"getEntity"),shooter=maybe(projectile,"getShooter");
        if(shooter!=null&&player(shooter)&&"hailstorm".equals(relic(main(shooter)))){
          visual(projectile,"hailstorm_bullet",6);
        }
      }catch(Throwable ignored){}
    }
    private final Map<UUID,Boolean> generatedAttack=new HashMap<>();
    private void hurt(Object from,Object target,double rawDamage){
      if(!player(target)||!player(from))return;
      if(generatedAttack.getOrDefault(id(from),false))return;
      generatedAttack.put(id(from),true);
      try{call(target,"damage",rawDamage,from);}finally{generatedAttack.remove(id(from));}
    }
    private void launch(Object target,double x,double y,double z){
      Object v=call(target,"getVelocity");call(v,"setX",number(call(v,"getX"))+x);
      call(v,"setY",Math.max(number(call(v,"getY")),y));call(v,"setZ",number(call(v,"getZ"))+z);
      call(target,"setVelocity",v);
    }
    private void knock(Object target,Object from,double horizontal,double y){
      Object f=call(from,"getLocation"),t=call(target,"getLocation");Object vector=call(t,"toVector");
      call(vector,"subtract",call(f,"toVector"));call(vector,"setY",0.0);
      if(number(call(vector,"length"))<.1)vector=vec(from,1);
      normalize(vector);call(vector,"multiply",horizontal);call(vector,"setY",y);call(target,"setVelocity",vector);
    }
    private void interact(Object e){
      Object p=call(e,"getPlayer");String relic=relic(main(p));
      if(!known(relic))return;
      Object hand=maybe(e,"getHand");
      if(hand!=null && !String.valueOf(hand).equals("HAND"))return;
      String action=String.valueOf(call(e,"getAction"));
      if("deadpoint".equals(relic)&&action.startsWith("LEFT_CLICK")){
        UUID uid=id(p);
        if(thrustUntil.getOrDefault(uid,0L)>now()){
          thrustUntil.remove(uid);phantomThrust(p);
        }
        if(unlocked(p,0)&&ready(p,"lunge")){
          cooldown(p,"lunge",10);
          runLater(1,()->syncLunge(p));
        }
      }
      if("parallax".equals(relic) && action.startsWith("RIGHT_CLICK")){
        if(!ready(p,"parallax_shot")){cancel(e);send(p,"&7Parallax is reloading.");return;}
        maintainAmmo(p);
        // If there is no free inventory slot, a timed virtual arrow still enables firing.
        if(dummyArrowSlots.getOrDefault(id(p),-2)==-1){
          cancel(e);
          runLater(14,()->{if("parallax".equals(relic(main(p))) && ready(p,"parallax_shot"))launchArrow(p,1.0);});
        }
      }
    }
    private void phantomThrust(Object p){
      sound(p,"howluma:ability.deadpoint",1f,1.3f);
      Object world=call(p,"getWorld");Object look=normalize(vector(p));Object base=call(p,"getEyeLocation");
      double dx=number(call(look,"getX")),dy=number(call(look,"getY")),dz=number(call(look,"getZ"));
      Set<UUID> hit=new HashSet<>();
      for(double r=0.7;r<=8;r+=.65){
        Object pos=call(call(base,"clone"),"add",dx*r,dy*r,dz*r);
        Object b=maybe(pos,"getBlock");Object mat=b==null?null:maybe(b,"getType");
        if(Boolean.TRUE.equals(maybe(mat,"isSolid")))break;
        if(Math.round(r*2)%3==0)display(world,pos,"phantom_thrust",5);
        for(Object victim:players(world))if(!id(victim).equals(id(p))&&!hit.contains(id(victim))&&distanceLocation(pos,victim)<1.2){
          hit.add(id(victim));hurt(p,victim,r>=6.8?6:4);
          knock(victim,p,1.05,.24);sound(victim,"ENTITY_PLAYER_ATTACK_KNOCKBACK",1.15f,.7f);
        }
      }
    }
    private void faultlineUpheaval(Object p){
      Object world=call(p,"getWorld");sound(p,"howluma:ability.faultline",1.3f,.75f);
      visual(p,"faultline_launch",15);particle(p,"CLOUD",34,1.0,.2,1.0);
      Object eye=vector(p);double dx=number(call(eye,"getX")),dz=number(call(eye,"getZ"));
      for(Object v:players(world))if(!id(v).equals(id(p))&&distance(p,v)<4.4){
        Object direction=call(call(v,"getLocation"),"toVector");call(direction,"subtract",call(call(p,"getLocation"),"toVector"));
        call(direction,"setY",0.0);double length=Math.max(.01,number(call(direction,"length")));
        double dot=(dx*number(call(direction,"getX"))+dz*number(call(direction,"getZ")))/length;
        if(dot>=.15){launch(v,0,1.0,0);visual(v,"faultline_launch",10);}
      }
      launch(p,0,1.12,0);
    }
    private void breakneck(Object p){}
    private void held(Object e){
      Object p=call(e,"getPlayer");Object inv=call(p,"getInventory");
      int slot=((Number)call(e,"getNewSlot")).intValue();
      Object next=call(inv,"getItem",slot);String r=relic(next);
      String previous=lastHeld.getOrDefault(id(p),relic(main(p)));
      if(!"flicker".equals(r) && "flicker".equals(previous))lastOtherHeld.put(id(p),now());
      if(!"flicker".equals(r))lastOtherHeld.putIfAbsent(id(p),now());
      if("flicker".equals(r)&&!"flicker".equals(previous)&&unlocked(p,5)){
        if(now()-lastOtherHeld.getOrDefault(id(p),now())>=2000){
          quickdrawUntil.put(id(p),now()+2500);sound(p,"ITEM_ARMOR_EQUIP_CHAIN",.65f,1.7f);
          send(p,"&aQuickdraw primed!");
        }
      }
      lastHeld.put(id(p),r);
      if(!"parallax".equals(r))removeAmmo(p);
      if("parallax".equals(r))runLater(1,()->maintainAmmo(p));
      if("deadpoint".equals(r))runLater(1,()->syncLunge(p));
      if("faultline".equals(r))runLater(1,()->syncWindBurst(p));
    }
    private void staffStrike(Object p,Object victim){
      UUID uid=id(p);long time=now();ArrayDeque<Long> hits=staffHits.computeIfAbsent(uid,k->new ArrayDeque<>());
      hits.addLast(time);while(!hits.isEmpty()&&time-hits.peekFirst()>7000)hits.removeFirst();
      if(hits.size()>=3){
        hits.clear();runLater(1,()->sweep(p,5,.65,2,"crescendo_slash","ENTITY_EVOKER_CAST_SPELL"));
      }
      if(unlocked(p,5)){
        Map<String,Long> timeouts=timeouts().computeIfAbsent(uid,k->new HashMap<>());
        String key="staff_guard_hits";long first=timeouts.getOrDefault(key,0L);
        if(time-first<4000 && ready(p,"harmonic_guard")){
          cooldown(p,"harmonic_guard",20);staffShield.put(uid,now()+3000);staffShieldHealth.put(uid,3.0);
          timeouts.remove(key);sound(p,"BLOCK_AMETHYST_CLUSTER_HIT",.95f,.8f);
          visual(p,"crescendo_rune",14);send(p,"&eHarmonic Guard &7absorbs 1.5 hearts for 3s.");
        }else timeouts.put(key,time);
      }
    }
    private Map<UUID,Map<String,Long>> timeouts(){return timeouts;}
    private void sweep(Object p,double length,double width,double raw,String effect,String sound){
      Object world=call(p,"getWorld"),origin=call(p,"getEyeLocation"),v=normalize(vector(p));
      double dx=number(call(v,"getX")),dy=number(call(v,"getY")),dz=number(call(v,"getZ"));
      Set<UUID> hits=new HashSet<>();
      for(double t=1;t<=length;t+=1.0){
        Object pos=call(call(origin,"clone"),"add",dx*t,dy*t,dz*t);
        Object material=maybe(maybe(pos,"getBlock"),"getType");if(Boolean.TRUE.equals(maybe(material,"isSolid")))break;
        display(world,pos,effect,7);
        for(Object candidate:players(world))if(!candidate.equals(p) && hits.add(id(candidate))){
          if(distanceLocation(pos,candidate)<=width+1){
            double toDeal=raw;
            if("crescendo_blade".equals(effect)){
              Map<UUID,Double> used=finaleDamage.computeIfAbsent(id(p),k->new HashMap<>());
              toDeal=Math.max(0,Math.min(raw,8.0-used.getOrDefault(id(candidate),0.0)));
              if(toDeal>0)used.put(id(candidate),used.getOrDefault(id(candidate),0.0)+toDeal);
            }
            if(toDeal>0)hurt(p,candidate,toDeal);
          }
          else hits.remove(id(candidate));
        }
      }
      sound(p,sound,1.2f,.85f);
    }
    private void conjureBlades(Object p){
      Object loc=call(p,"getLocation"),world=call(p,"getWorld");
      for(int i=-1;i<=1;i++){
        Object pos=call(call(loc,"clone"),"add",i*1.15,1.9,-.65);
        display(world,pos,"crescendo_blade",105);
      }
    }
    private void fireBlade(Object p){
      int left=bladesLeft.getOrDefault(id(p),0);if(left<=0)return;
      bladesLeft.put(id(p),left-1);
      sweep(p,13,.75,3.0,"crescendo_blade","ENTITY_EVOKER_CAST_SPELL");
      send(p,"&eGrand Finale: &f"+(left-1)+" &7blades remaining.");
    }
    private void flickerStrike(Object p,Object victim,Object e){
      if(unlocked(p,0)){
        Object f=call(victim,"getLocation"),t=call(p,"getLocation");
        Object toAttacker=call(call(t,"toVector"),"subtract",call(f,"toVector"));call(toAttacker,"setY",0.0);
        if(number(call(toAttacker,"length"))>.05){
          normalize(toAttacker);Object look=vector(victim);call(look,"setY",0.0);normalize(look);
          double dot=number(call(look,"dot",toAttacker));
          UUID owner=id(p),target=id(victim);
          long last=blindside.computeIfAbsent(owner,k->new HashMap<>()).getOrDefault(target,0L);
          if(dot<.5 && now()-last>5000){
            blindside.get(owner).put(target,now());meleeBonus(e,2);
            sound(p,"ENTITY_PLAYER_ATTACK_CRIT",1.0f,1.5f);visual(victim,"flicker_cut",8);
          }
        }
      }
      if(unlocked(p,5)&&quickdrawUntil.getOrDefault(id(p),0L)>now()){
        double original=number(call(e,"getDamage")),finalD=number(call(e,"getFinalDamage"));
        meleeBonus(e,Math.max(0,(original-finalD)*.25));quickdrawUntil.remove(id(p));
        sound(p,"ENTITY_PLAYER_ATTACK_SWEEP",1.0f,1.4f);
      }
      if(unlocked(p,7)&&waltzUntil.getOrDefault(id(p),0L)>now()){
        int hits=waltzHits.getOrDefault(id(p),0);
        if(hits<3){
          int next=hits+1;meleeBonus(e, switch(next){case 1->1;case 2->1.5;default->2;});
          waltzHits.put(id(p),next);visual(victim,"flicker_cut",12);
          sound(p,"ENTITY_PLAYER_ATTACK_SWEEP",.8f,1.05f+next*.16f);
        }
      }
    }
    private void feintstep(Object p){
      Object base=call(p,"getLocation");afterimage(p,base);
      Object velocity=call(p,"getVelocity");
      double x=number(call(velocity,"getX")),z=number(call(velocity,"getZ"));
      double length=Math.hypot(x,z);
      Object direction;
      if(length<.08){direction=vec(p,-1.45);}else{
        direction=call(velocity,"clone");call(direction,"setY",0.0);normalize(direction);call(direction,"multiply",1.45);
      }
      call(direction,"setY",.11);call(p,"setVelocity",direction);
      sound(p,"howluma:ability.flicker",.9f,1.2f);particle(p,"CLOUD",21,.3,.45,.3);
      visual(atLocation(call(p,"getWorld"),base),"flicker_afterimage",28);
    }
    private void afterimage(Object p,Object pos){
      try {
        Object world=call(p,"getWorld");Class<?> c=Class.forName("org.bukkit.entity.ArmorStand");
        Object stand=call(world,"spawn",pos,c);
        call(stand,"setGravity",false);call(stand,"setInvulnerable",true);
        maybe(stand,"setSilent",true);maybe(stand,"setArms",true);maybe(stand,"setBasePlate",false);
        Object equipment=call(stand,"getEquipment");Object armor=call(p,"getInventory");
        for(String part:new String[]{"Helmet","Chestplate","Leggings","Boots"}){
          Object item=maybe(armor,"get"+part);
          if(item!=null)maybe(equipment,"set"+part,item);
        }
        Object skull=newItem("PLAYER_HEAD");Object skullMeta=call(skull,"getItemMeta");
        maybe(skullMeta,"setOwningPlayer",p);call(skull,"setItemMeta",skullMeta);call(equipment,"setHelmet",skull);
        Object held=main(p);maybe(equipment,"setItemInMainHand",held);
        runLater(40,()->maybe(stand,"remove"));
      }catch(Throwable ignored){}
    }
    private void syncWindBurst(Object p){
      Object stack=main(p);if(!"faultline".equals(relic(stack)))return;
      Object enchanted=enchant("WIND_BURST");if(enchanted==null)return;
      boolean have=number(maybe(stack,"getEnchantmentLevel",enchanted))>0;
      if(unlocked(p,5) && !have){addEnchant(stack,"WIND_BURST",1);call(call(p,"getInventory"),"setItemInMainHand",stack);}
      if(!unlocked(p,5) && have){removeEnchant(stack,"WIND_BURST");call(call(p,"getInventory"),"setItemInMainHand",stack);}
    }
    private void syncLunge(Object p){
      Object stack=main(p);if(!"deadpoint".equals(relic(stack)))return;
      Object enchanted=enchant("LUNGE");if(enchanted==null)return;
      boolean have=number(maybe(stack,"getEnchantmentLevel",enchanted))>0;
      boolean eligible=unlocked(p,0)&&ready(p,"lunge");
      if(eligible&&!have){addEnchant(stack,"LUNGE",3);call(call(p,"getInventory"),"setItemInMainHand",stack);}
      if(!eligible&&have){removeEnchant(stack,"LUNGE");call(call(p,"getInventory"),"setItemInMainHand",stack);}
    }
    private void syncWaltz(Object p){
      if(waltzUntil.getOrDefault(id(p),0L)<=now())waltzBoost(p,false);
    }
    private void waltzBoost(Object p,boolean enabled){
      try {
        Object att=staticField("org.bukkit.attribute.Attribute","ATTACK_SPEED");
        if(att==null)att=staticField("org.bukkit.attribute.Attribute","GENERIC_ATTACK_SPEED");
        Object instance=call(p,"getAttribute",att);if(instance==null)return;
        String key="spreecore:bladewaltz_speed";
        Collection<?> mods=(Collection<?>)call(instance,"getModifiers");
        for(Object mod:new ArrayList<>(mods)){
          if(String.valueOf(maybe(mod,"getKey")).equals(key))call(instance,"removeModifier",mod);
        }
        if(!enabled)return;
        Class<?> modifier=Class.forName("org.bukkit.attribute.AttributeModifier");
        Class<?> op=Class.forName("org.bukkit.attribute.AttributeModifier$Operation");
        Object oper=Enum.valueOf((Class)op.asSubclass(Enum.class),"ADD_NUMBER");
        Object add=modifier.getConstructor(Class.forName("org.bukkit.NamespacedKey"),double.class,op)
            .newInstance(key("spreecore","bladewaltz_speed"),.5,oper);
        call(instance,"addModifier",add);
      }catch(Throwable ignored){}
    }
    private void purgeVirtualAmmo(Object p){
      Object inv=call(p,"getInventory");Object contents=call(inv,"getContents");
      if(!(contents instanceof Object[] array))return;
      for(int slot=0;slot<array.length;slot++)if("parallax_ammo".equals(relicAmmo(array[slot]))){
        call(inv,"setItem",slot,(Object)null);
      }
      dummyArrowSlots.remove(id(p));
    }
    private void virtualAmmoClick(Object e){
      if("parallax_ammo".equals(relicAmmo(maybe(e,"getCurrentItem"))) ||
         "parallax_ammo".equals(relicAmmo(maybe(e,"getCursor"))))cancel(e);
    }
    private void virtualAmmoDrag(Object e){
      if("parallax_ammo".equals(relicAmmo(maybe(e,"getOldCursor"))))cancel(e);
    }
    private void virtualAmmoDrop(Object e){
      Object item=maybe(maybe(e,"getItemDrop"),"getItemStack");
      if("parallax_ammo".equals(relicAmmo(item)))cancel(e);
    }
    private void virtualAmmoDeath(Object e){
      Object drops=maybe(e,"getDrops");
      if(drops instanceof Collection<?> collection){collection.removeIf(x->"parallax_ammo".equals(relicAmmo(x)));}
      Object p=maybe(e,"getEntity");if(p!=null)dummyArrowSlots.remove(id(p));
    }
    private void maintainAmmo(Object p){
      if(!"parallax".equals(relic(main(p))))return;
      Object inv=call(p,"getInventory");UUID owner=id(p);
      int old=dummyArrowSlots.getOrDefault(owner,-2);
      if(old>=0){Object item=call(inv,"getItem",old);if("parallax_ammo".equals(relicAmmo(item)))return;dummyArrowSlots.remove(owner);}
      try {
        Object arrowMaterial=Enum.valueOf((Class)Class.forName("org.bukkit.Material").asSubclass(Enum.class),"ARROW");
        if(Boolean.TRUE.equals(maybe(inv,"contains",arrowMaterial)))return;
        int empty=((Number)call(inv,"firstEmpty")).intValue();
        if(empty<0){dummyArrowSlots.put(owner,-1);return;}
        Object stack=newItem("ARROW");Object meta=call(stack,"getItemMeta");putPdc(meta,"virtual_ammo","parallax_ammo");call(stack,"setItemMeta",meta);
        call(inv,"setItem",empty,stack);dummyArrowSlots.put(owner,empty);
      }catch(Throwable ex){log.warning("Virtual Parallax ammo: "+ex);}
    }
    private String relicAmmo(Object stack){
      Object m=meta(stack);if(m==null)return "";
      Object v=maybe(call(m,"getPersistentDataContainer"),"get",key("spreecore","virtual_ammo"),pdcType("STRING"));
      return v instanceof String?(String)v:"";
    }
    private void removeAmmo(Object p){
      Integer slot=dummyArrowSlots.remove(id(p));if(slot==null||slot<0)return;
      Object inv=call(p,"getInventory"),stack=call(inv,"getItem",slot);
      if("parallax_ammo".equals(relicAmmo(stack)))call(inv,"setItem",slot,(Object)null);
    }
    private static final class Shot{
      final UUID arrow;final Object owner;final long start;final double force;
      boolean bounced,redirected,crossfire;
      Shot(UUID arrow,Object owner,double force){this.arrow=arrow;this.owner=owner;this.force=force;this.start=now();}
    }
    private void shoot(Object e){
      Object bow=maybe(e,"getBow");if(!"parallax".equals(relic(bow)))return;
      Object p=call(e,"getEntity");if(!player(p))return;
      cancel(e); // Vanilla consumes neither player ammunition nor phantom ammunition.
      if(!ready(p,"parallax_shot")){send(p,"&7Parallax is reloading.");return;}
      double power=number(call(e,"getForce"));launchArrow(p,Math.max(.1,power));
    }
    private void launchArrow(Object p,double force){
      if(!ready(p,"parallax_shot"))return;
      try{
        Class<?> arrowType=Class.forName("org.bukkit.entity.Arrow");Object projectile=call(p,"launchProjectile",arrowType);
        double speed=1.0+2.1*force;call(projectile,"setVelocity",vec(p,speed));
        maybe(projectile,"setCritical",force>.92);
        Object pickup=Enum.valueOf((Class)Class.forName("org.bukkit.entity.AbstractArrow$PickupStatus").asSubclass(Enum.class),"DISALLOWED");
        call(projectile,"setPickupStatus",pickup);
        Shot shot=new Shot(id(projectile),p,force);
        shot.crossfire=crossfireArmed.getOrDefault(id(p),0L)>now();
        if(shot.crossfire){crossfireArmed.remove(id(p));conjureArchers(p);visual(projectile,"parallax_beam",10);}
        if(arcshiftArmed.getOrDefault(id(p),0L)>now()){
          arcshiftArmed.remove(id(p));controlledArrow.put(id(p),shot.arrow);cooldown(p,"arcshift",20);
        }
        arrows.put(shot.arrow,shot);
        cooldown(p,"parallax_shot",10);
        sound(p,shot.crossfire?"howluma:ability.parallax":"ENTITY_ARROW_SHOOT",1.35f,shot.crossfire?1.0f:.8f);
        particle(p,"CRIT",12,.15,.12,.15);
      }catch(Throwable err){log.warning("Parallax shot failed: "+err);}
    }
    private void impact(Object e){
      Object proj=call(e,"getEntity");Shot shot=arrows.get(id(proj));if(shot==null)return;
      Object block=maybe(e,"getHitBlock");
      if(block!=null && !shot.bounced){
        Object face=maybe(e,"getHitBlockFace");
        Object normal=face==null?null:maybe(face,"getDirection");
        if(normal!=null){
          Object v=call(proj,"getVelocity");double nx=number(call(normal,"getX")),ny=number(call(normal,"getY")),nz=number(call(normal,"getZ"));
          double vx=number(call(v,"getX")),vy=number(call(v,"getY")),vz=number(call(v,"getZ"));
          double dot=vx*nx+vy*ny+vz*nz;
          // Reflect against the impacted face normal, retaining 75 percent speed.
          Object reflected=call(v,"clone");call(reflected,"setX",(vx-2*dot*nx)*.75);
          call(reflected,"setY",(vy-2*dot*ny)*.75);call(reflected,"setZ",(vz-2*dot*nz)*.75);
          Object shooter=shot.owner;
          try{
            Object projectile=call(shooter,"launchProjectile",Class.forName("org.bukkit.entity.Arrow"));
            Object near=call(proj,"getLocation");call(near,"add",nx*.5,ny*.5,nz*.5);
            call(projectile,"teleport",near);call(projectile,"setVelocity",reflected);
            Object pickup=Enum.valueOf((Class)Class.forName("org.bukkit.entity.AbstractArrow$PickupStatus").asSubclass(Enum.class),"DISALLOWED");
            call(projectile,"setPickupStatus",pickup);
            Shot bounced=new Shot(id(projectile),shooter,shot.force);bounced.bounced=true;bounced.crossfire=shot.crossfire;bounced.redirected=shot.redirected;
            arrows.put(bounced.arrow,bounced);controlledArrow.put(id(shooter),bounced.arrow);
            visual(proj,"parallax_ricochet",12);sound(proj,"BLOCK_AMETHYST_BLOCK_HIT",1.1f,1.25f);
          }catch(Throwable ignored){}
        }
      }
      arrows.remove(shot.arrow);controlledArrow.remove(id(shot.owner),shot.arrow);
    }
    private void conjureArchers(Object p){
      Object world=call(p,"getWorld"),origin=call(p,"getLocation"),v=vector(p);
      double x=number(call(v,"getZ")),z=-number(call(v,"getX"));double mag=Math.max(.01,Math.hypot(x,z));
      for(int s:new int[]{-1,1}){
        Object pos=call(call(origin,"clone"),"add",s*x/mag*1.45,1.0,s*z/mag*1.45);
        display(world,pos,"parallax_archer",40);
      }
    }
    private void chain(Object source,Object first,int remaining){
      if(remaining<=0||!player(first))return;
      Object w=call(first,"getWorld");Object selected=null;double dist=5.75;
      UUID owner=id(source);Map<UUID,Long> attacked=bladeVictims.computeIfAbsent(owner,x->new HashMap<>());
      attacked.put(id(first),now()+2500);
      for(Object p:players(w))if(!id(p).equals(id(first))&&!id(p).equals(owner)
          && attacked.getOrDefault(id(p),0L)<now()){
        double d=distance(first,p);if(d<dist){dist=d;selected=p;}
      }
      if(selected==null)return;
      attacked.put(id(selected),now()+2500);
      Object target=selected;
      sound(target,"BLOCK_AMETHYST_BLOCK_RESONATE",1.2f,.85f+remaining*.14f);
      visual(target,"parallax_beam",12);particle(target,"END_ROD",16,.25,.35,.25);
      hurt(source,target,Math.max(2.0,remaining*2.0));
      runLater(4,()->chain(source,target,remaining-1));
    }

}
