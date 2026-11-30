import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;

/** Bytecode adapters for user-supplied SpreeCore 2.0.8 (Paper 1.21.11). */
public final class SpreePatch211 {
  static final String EXT="dev/howluma/spreecore/expansion/LegendaryExpansion";
  static final String TYPE="dev/howluma/spreecore/LegendaryType";
  static final String MANAGER="dev/howluma/spreecore/LegendaryManager";
  static final String RULES="dev/howluma/spreecore/rules/RulesListener";
  static final String VIEW="org/bukkit/inventory/InventoryView";
  static final String ITEM="org/bukkit/inventory/ItemStack";
  static final String METHOD_SIG="(L"+TYPE+";Z)";
  static final String[][] ADD={
    {"DEADPOINT","deadpoint","Deadpoint","NETHERITE_SPEAR","\u00a73\u00a7lDeadpoint"},
    {"FAULTLINE","faultline","Faultline","MACE","\u00a7b\u00a7lFaultline"},
    {"PARALLAX","parallax","Parallax","BOW","\u00a76\u00a7lParallax"},
    {"CRESCENDO","crescendo","Crescendo","NETHERITE_SWORD","\u00a7e\u00a7lCrescendo"},
    {"FLICKER","flicker","Flicker","NETHERITE_SWORD","\u00a7a\u00a7lFlicker"}
  };
  static void pushInt(MethodVisitor mv,int n){if(n >= -1 && n<=5)mv.visitInsn(Opcodes.ICONST_0+n);else if(n<=127)mv.visitIntInsn(Opcodes.BIPUSH,n);else mv.visitIntInsn(Opcodes.SIPUSH,n);}
  static byte[] patchRules(byte[] source){
    ClassReader r=new ClassReader(source);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor mv=super.visitMethod(access,name,desc,signature,exceptions);
        if(!"collect".equals(name))return mv;
        return new MethodVisitor(Opcodes.ASM7,mv){
          @Override public void visitMethodInsn(int opcode,String owner,String name,String desc,boolean itf){
            if(opcode==Opcodes.INVOKEINTERFACE&&owner.equals(VIEW)&&name.equals("getItem")&&desc.equals("(I)L"+ITEM+";")){
              super.visitMethodInsn(Opcodes.INVOKESTATIC,RULES,"safeGetItem","(L"+VIEW+";I)L"+ITEM+";",false);
            }else super.visitMethodInsn(opcode,owner,name,desc,itf);
          }
        };
      }
      @Override public void visitEnd(){
        MethodVisitor m=super.visitMethod(Opcodes.ACC_PRIVATE|Opcodes.ACC_STATIC,"safeGetItem","(L"+VIEW+";I)L"+ITEM+";",null,null);
        Label begin=new Label(),end=new Label(),handler=new Label();
        m.visitTryCatchBlock(begin,end,handler,"java/lang/IndexOutOfBoundsException");
        m.visitCode();m.visitLabel(begin);m.visitVarInsn(Opcodes.ALOAD,0);m.visitVarInsn(Opcodes.ILOAD,1);
        m.visitMethodInsn(Opcodes.INVOKEINTERFACE,VIEW,"getItem","(I)L"+ITEM+";",true);
        m.visitLabel(end);m.visitInsn(Opcodes.ARETURN);
        m.visitLabel(handler);m.visitFrame(Opcodes.F_SAME1,0,null,1,new Object[]{"java/lang/IndexOutOfBoundsException"});
        m.visitInsn(Opcodes.POP);m.visitInsn(Opcodes.ACONST_NULL);m.visitInsn(Opcodes.ARETURN);
        m.visitMaxs(0,0);m.visitEnd();super.visitEnd();
      }
    },0);return w.toByteArray();
  }
  static byte[] patchType(byte[] source){
    ClassReader r=new ClassReader(source);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        if(name.equals("$values") && desc.equals("()[L"+TYPE+";")){
          MethodVisitor m=super.visitMethod(access,name,desc,signature,exceptions);m.visitCode();pushInt(m,12);
          m.visitTypeInsn(Opcodes.ANEWARRAY,TYPE);
          String[] originals={"TUNDRA","BUTCHERER","STORMBREAKER","AQUAFIER","DARKHEART","HAILSTORM","BLOODSBANE"};
          for(int i=0;i<12;i++){
            m.visitInsn(Opcodes.DUP);pushInt(m,i);String name0=i<7?originals[i]:ADD[i-7][0];
            m.visitFieldInsn(Opcodes.GETSTATIC,TYPE,name0,"L"+TYPE+";");m.visitInsn(Opcodes.AASTORE);
          }
          m.visitInsn(Opcodes.ARETURN);m.visitMaxs(0,0);m.visitEnd();return null;
        }
        MethodVisitor mv=super.visitMethod(access,name,desc,signature,exceptions);
        if(!name.equals("<clinit>"))return mv;
        return new MethodVisitor(Opcodes.ASM7,mv){
          boolean injected=false;
          @Override public void visitMethodInsn(int op,String owner,String method,String descriptor,boolean itf){
            if(!injected&&op==Opcodes.INVOKESTATIC&&owner.equals(TYPE)&&method.equals("$values")){
              injected=true;
              for(int i=0;i<ADD.length;i++){
                String[] def=ADD[i];
                super.visitTypeInsn(Opcodes.NEW,TYPE);super.visitInsn(Opcodes.DUP);
                super.visitLdcInsn(def[0]);pushInt(this,i+7);
                super.visitLdcInsn(def[1]);super.visitLdcInsn(def[2]);super.visitLdcInsn("Relic: "+def[2]);
                super.visitFieldInsn(Opcodes.GETSTATIC,"org/bukkit/Material",def[3],"Lorg/bukkit/Material;");
                super.visitLdcInsn(def[4]);
                super.visitMethodInsn(Opcodes.INVOKESPECIAL,TYPE,"<init>","(Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Lorg/bukkit/Material;Ljava/lang/String;)V",false);
                super.visitFieldInsn(Opcodes.PUTSTATIC,TYPE,def[0],"L"+TYPE+";");
              }
            }
            super.visitMethodInsn(op,owner,method,descriptor,itf);
          }
        };
      }
      @Override public void visitEnd(){
        for(String[] def:ADD){FieldVisitor fv=super.visitField(Opcodes.ACC_PUBLIC|Opcodes.ACC_STATIC|Opcodes.ACC_FINAL|Opcodes.ACC_ENUM,def[0],"L"+TYPE+";",null,null);fv.visitEnd();}
        super.visitEnd();
      }
    },0);return w.toByteArray();
  }
  static byte[] patchManager(byte[] source){
    ClassReader r=new ClassReader(source);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor mv=super.visitMethod(access,name,desc,signature,exceptions);
        if(name.equals("cooldown") && desc.equals("(Lorg/bukkit/entity/Player;L"+TYPE+";)V")){
          return new MethodVisitor(Opcodes.ASM7,mv){
            @Override public void visitInsn(int opcode){
              if(opcode==Opcodes.RETURN){super.visitVarInsn(Opcodes.ALOAD,1);super.visitVarInsn(Opcodes.ALOAD,2);
                super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"legacyActivated","(Ljava/lang/Object;Ljava/lang/Object;)V",false);}
              super.visitInsn(opcode);
            }
          };
        }
        if(!(name.equals("create")&&desc.equals(METHOD_SIG+"L"+ITEM+";")) && !(name.equals("buildLore")&&desc.equals(METHOD_SIG+"Ljava/util/List;")))return mv;
        boolean item=name.equals("create");String resultType=item?ITEM:"java/util/List";
        return new MethodVisitor(Opcodes.ASM7,mv){
          @Override public void visitCode(){
            super.visitCode();
            Label skip=new Label();
            super.visitVarInsn(Opcodes.ALOAD,1);super.visitVarInsn(Opcodes.ILOAD,2);
            super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,item?"createForType":"loreForType","(Ljava/lang/Object;Z)Ljava/lang/Object;",false);
            super.visitTypeInsn(Opcodes.CHECKCAST,resultType);super.visitInsn(Opcodes.DUP);
            super.visitJumpInsn(Opcodes.IFNULL,skip);super.visitInsn(Opcodes.ARETURN);
            super.visitLabel(skip);super.visitFrame(Opcodes.F_SAME1,0,null,1,new Object[]{resultType});super.visitInsn(Opcodes.POP);
          }
          @Override public void visitInsn(int op){
            if(!item && op==Opcodes.ARETURN){super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"normalizeLegacyLore","(Ljava/util/List;)Ljava/util/List;",false);}
            super.visitInsn(op);
          }
        };
      }
    },0);return w.toByteArray();
  }
  static byte[] patchFinal(byte[] source){
    ClassReader r=new ClassReader(source);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor m=super.visitMethod(access,name,desc,signature,exceptions);
        if(!name.equals("launchIce")||!desc.equals("(Lorg/bukkit/entity/Player;ZZ)V"))return m;
        return new MethodVisitor(Opcodes.ASM7,m){
          @Override public void visitCode(){super.visitCode();super.visitVarInsn(Opcodes.ALOAD,1);
            super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"hailstormFired","(Ljava/lang/Object;)V",false);}
        };
      }
    },0);return w.toByteArray();
  }
  static byte[] patchLore(byte[] source){
    ClassReader r=new ClassReader(source);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor mv=super.visitMethod(access,name,desc,signature,exceptions);
        if(!Set.of("forItem","replaceCreatedLore","replaceMigratedLore","forItemOriginal1853").contains(name)||!desc.endsWith("Ljava/util/List;"))return mv;
        return new MethodVisitor(Opcodes.ASM7,mv){
          @Override public void visitInsn(int op){
            if(op==Opcodes.ARETURN)super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"normalizeLegacyLore","(Ljava/util/List;)Ljava/util/List;",false);
            super.visitInsn(op);
          }
        };
      }
    },0);return w.toByteArray();
  }
  public static void main(String[]args) throws Exception{
    Path input=Path.of(args[0]),output=Path.of(args[1]);String type=args[2];
    byte[] bytes=Files.readAllBytes(input),updated=switch(type){case "rules"->patchRules(bytes);case "type"->patchType(bytes);case "manager"->patchManager(bytes);case "final"->patchFinal(bytes);case "lore"->patchLore(bytes);default->throw new IllegalArgumentException(type);};
    Files.createDirectories(output.getParent());Files.write(output,updated);System.out.println(type+" bytes "+bytes.length+" -> "+updated.length);
  }
}