package dev.howluma.spreecore.expansion;

import java.lang.reflect.Field;
import java.util.*;

/**
 * The native legacy legendary color-gradient name and tooltip-frame system
 * supports seven original IDs. Add the same experience for the five newer IDs
 * without changing original names, frames, or the original rendering layout.
 */
public final class LegendaryVisualParity {
  private LegendaryVisualParity(){}
  private record Hue(String name,int highlight,int shadow){}
  private static final Map<String,Hue> HUES=Map.of(
    "deadpoint",new Hue("Deadpoint",0xF07469,0x682A39),
    "faultline",new Hue("Faultline",0xE5A16A,0x6C3F31),
    "parallax",new Hue("Parallax",0xF5D37F,0x87602C),
    "crescendo",new Hue("Crescendo",0xF5B9AA,0x966E64),
    "flicker",new Hue("Flicker",0xB4EFCE,0x367458));
  private static String id(Object input){
    if(input==null)return "";
    if(input instanceof String text)return simplify(text);
    try{Field f=input.getClass().getField("id");return simplify(String.valueOf(f.get(input)));}
    catch(Throwable ignored){return simplify(String.valueOf(input));}
  }
  private static String simplify(String text){return text.toLowerCase(Locale.ROOT).replace("_","").replace("-","").replace(" ","");}
  /** Null delegates to the untouched original native palette. */
  public static String gradientName(String raw){
    Hue hue=HUES.get(id(raw));if(hue==null)return null;
    StringBuilder b=new StringBuilder();
    String title=hue.name;
    int count=title.replace(" ","").length(),position=0;
    for(char c:title.toCharArray()){
      if(c==' '){b.append(' ');continue;}
      double t=count<=1?0:(double)position++/(count-1);
      int a=hue.highlight,bg=hue.shadow;
      int r=(int)Math.round(((a>>16)&255)*(1-t)+((bg>>16)&255)*t);
      int g=(int)Math.round(((a>>8)&255)*(1-t)+((bg>>8)&255)*t);
      int bl=(int)Math.round((a&255)*(1-t)+(bg&255)*t);
      String hex=String.format(Locale.ROOT,"%06x",(r<<16)|(g<<8)|bl);
      b.append('\u00a7').append('x');for(char h:hex.toCharArray())b.append('\u00a7').append(h);
      b.append("\u00a7l").append(c);
    }
    return b.toString();
  }
  /** Reconcile names for the native item factory, menus and held-item refresh. */
  public static String nameForType(String original,String rawId){
    String recolored=gradientName(rawId);
    return recolored==null?original:recolored;
  }
  /** Patch the ORIGINAL dropped-item glow registry, rather than adding a
   * competing scoreboard task that flickers with the legacy plugin. */
  public static void extendDropGlowColors(Map<String,String> colors,Map<String,String> teams){
    Map<String,String> additions=Map.of(
      "deadpoint","RED", "faultline","GOLD", "parallax","YELLOW",
      "crescendo","WHITE", "flicker","GREEN");
    for(Map.Entry<String,String> entry:additions.entrySet()){
      colors.put(entry.getKey(),entry.getValue());
      teams.put(entry.getKey(),"spree_l_"+entry.getKey().substring(0,Math.min(5,entry.getKey().length())));
    }
  }
  /** Only new IDs; old seven continue to return native tooltip sprites. */
  public static String tooltipId(Object type){String id=id(type);return HUES.containsKey(id)?id:null;}
}
