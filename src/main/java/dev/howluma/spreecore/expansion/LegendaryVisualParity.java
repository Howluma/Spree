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
    "deadpoint",new Hue("Deadpoint",0x65DAE4,0x1B586B),
    "faultline",new Hue("Faultline",0xB4EEFF,0x386578),
    "parallax",new Hue("Parallax",0xFFD58D,0x995F2E),
    "crescendo",new Hue("Crescendo",0xFFE7A2,0x8C6D35),
    "flicker",new Hue("Flicker",0xB1F4CA,0x37795E));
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
  /** Only new IDs; old seven continue to return native tooltip sprites. */
  public static String tooltipId(Object type){String id=id(type);return HUES.containsKey(id)?id:null;}
}
