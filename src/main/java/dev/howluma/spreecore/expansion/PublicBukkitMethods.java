package dev.howluma.spreecore.expansion;

import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Invoke Paper methods through public Bukkit API types, never package-private CraftMetaItem. */
public final class PublicBukkitMethods {
  private PublicBukkitMethods(){}
  private record Signature(Class<?> owner,String name,List<Class<?>> arguments,boolean isStatic){}
  private static final class Missing {}
  private static final Map<Signature,Method> CACHE=new ConcurrentHashMap<>();
  public static Object call(Object receiver,String name,Object... args)throws Exception{
    if(receiver==null)throw new IllegalArgumentException("null receiver for "+name);
    return invoke(receiver.getClass(),receiver,name,args,false);
  }
  public static Object staticCall(Class<?> owner,String name,Object... args)throws Exception{
    return invoke(owner,null,name,args,true);
  }
  private static Object invoke(Class<?> owner,Object receiver,String name,Object[] args,boolean staticOnly)throws Exception{
    List<Class<?>> types=new ArrayList<>(args.length);
    for(Object a:args)types.add(a==null?Missing.class:a.getClass());
    Signature signature=new Signature(owner,name,List.copyOf(types),staticOnly);
    Method method=CACHE.get(signature);
    if(method==null){method=find(owner,receiver,name,args,staticOnly);CACHE.putIfAbsent(signature,method);}
    try{return method.invoke(receiver,args);}
    catch(InvocationTargetException e){
      Throwable cause=e.getCause();
      if(cause instanceof Exception x)throw x;
      if(cause instanceof Error x)throw x;
      throw new RuntimeException(cause);
    }
  }
  private static Method find(Class<?> owner,Object target,String name,Object[] args,boolean staticOnly)throws Exception{
    List<Method> candidates=new ArrayList<>();
    for(Method m:owner.getMethods())if(m.getName().equals(name)&&m.getParameterCount()==args.length
          &&(!staticOnly||Modifier.isStatic(m.getModifiers()))&&matches(m,args))candidates.add(m);
    candidates.sort(Comparator.comparingInt(m->(m.isBridge()?8:0)+(m.isSynthetic()?4:0)+
          (!Modifier.isPublic(m.getDeclaringClass().getModifiers())?2:0)));
    for(Method m:candidates){
      if(accessible(m,target))return m;
      Method api=publicSupertypeMethod(owner,m,target);
      if(api!=null)return api;
      try{if(m.trySetAccessible()&&accessible(m,target))return m;}
      catch(RuntimeException ignored){}
    }
    throw new NoSuchMethodException(owner.getName()+"."+name+Arrays.toString(args));
  }
  private static boolean matches(Method m,Object[] args){
    Class<?>[] parameters=m.getParameterTypes();
    for(int i=0;i<parameters.length;i++){
      if(args[i]==null){if(parameters[i].isPrimitive())return false;continue;}
      Class<?> p=parameters[i];
      if(p.isPrimitive())p=switch(p.getName()){
        case "boolean"->Boolean.class;case "byte"->Byte.class;case "short"->Short.class;
        case "char"->Character.class;case "int"->Integer.class;case "long"->Long.class;
        case "float"->Float.class;case "double"->Double.class;default->p;};
      if(!p.isInstance(args[i]))return false;
    }
    return true;
  }
  private static boolean accessible(Method m,Object receiver){
    try{return m.canAccess(receiver);}catch(RuntimeException e){return false;}
  }
  private static Method publicSupertypeMethod(Class<?> owner,Method desired,Object target){
    Deque<Class<?>> pending=new ArrayDeque<>();
    Set<Class<?>> visited=new HashSet<>();pending.add(owner);
    while(!pending.isEmpty()){
      Class<?> type=pending.removeFirst();
      if(!visited.add(type))continue;
      if(Modifier.isPublic(type.getModifiers())){
        try{
          Method api=type.getMethod(desired.getName(),desired.getParameterTypes());
          if(!api.isBridge()&&accessible(api,target))return api;
        }catch(NoSuchMethodException ignored){}
      }
      for(Class<?> iface:type.getInterfaces())pending.addLast(iface);
      if(type.getSuperclass()!=null)pending.addLast(type.getSuperclass());
    }
    return null;
  }
}
