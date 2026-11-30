import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;

/** Minimal targeted hooks on the original native classes. Fails closed if an expected method changed. */
public final class SpreePatch215 {
  static final String NATIVE="dev/howluma/spreecore/FinalLegendaries1868";
  static final String DARK="dev/howluma/spreecore/expansion/DarkheartEffects";
  static final String PARITY="dev/howluma/spreecore/expansion/LegendaryVisualParity";
  static final String FRAME="dev/howluma/spreecore/LegendaryFrameStyles";
  static final String PALETTE="dev/howluma/spreecore/LegendaryNamePalette";
  static byte[] instrumentNative(byte[] bytes){
    ClassReader r=new ClassReader(bytes);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    int[] tick={0}, exchange={0}, tickReturns={0};
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor base=super.visitMethod(access,name,desc,signature,exceptions);
        if(name.equals("update")&&desc.equals("()V")){
          tick[0]++;
          return new MethodVisitor(Opcodes.ASM7,base){
            @Override public void visitInsn(int opcode){
              if(opcode==Opcodes.RETURN){
                tickReturns[0]++;
                super.visitVarInsn(Opcodes.ALOAD,0);
                super.visitMethodInsn(Opcodes.INVOKESTATIC,DARK,"tick","(Ljava/lang/Object;)V",false);
              }
              super.visitInsn(opcode);
            }
          };
        }
        if(name.equals("lambda$exchange$4") && desc.equals("(Lorg/bukkit/entity/Player;Lorg/bukkit/entity/Player;)V")){
          exchange[0]++;
          return new MethodVisitor(Opcodes.ASM7,base){
            private int sounds=0;
            @Override public void visitMethodInsn(int opcode,String owner,String method,String descriptor,boolean isInterface){
              super.visitMethodInsn(opcode,owner,method,descriptor,isInterface);
              // The first teleport sound occurs ONLY after the native method
              // has successfully teleported both caster and target (rollback
              // and invalid destinations return before this site).
              if(owner.equals(NATIVE)&&method.equals("sound")&&descriptor.equals("(Lorg/bukkit/Location;Ljava/lang/String;F)V")&&++sounds==1){
                super.visitVarInsn(Opcodes.ALOAD,1);
                super.visitVarInsn(Opcodes.ALOAD,2);
                super.visitMethodInsn(Opcodes.INVOKESTATIC,DARK,"exchangeSuccessful","(Ljava/lang/Object;Ljava/lang/Object;)V",false);
              }
            }
            @Override public void visitEnd(){
              if(sounds!=2)throw new IllegalStateException("Abyssal exchange success block changed: "+sounds+" sound calls");
              super.visitEnd();
            }
          };
        }
        return base;
      }
    },0);
    if(tick[0]!=1||exchange[0]!=1||tickReturns[0]<2)throw new IllegalStateException("Darkheart native methods changed unexpectedly "+Arrays.toString(tick)+" "+Arrays.toString(exchange)+" returns="+tickReturns[0]);
    return w.toByteArray();
  }
  static byte[] instrumentFrame(byte[] bytes){
    ClassReader r=new ClassReader(bytes);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);
    int[] hit={0};
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] ex){
        MethodVisitor base=super.visitMethod(access,name,desc,sig,ex);
        if(!name.equals("idFor")||!desc.equals("(Ljava/lang/Object;)Ljava/lang/String;"))return base;
        hit[0]++;
        return new MethodVisitor(Opcodes.ASM7,base){
          @Override public void visitCode(){
            super.visitCode();Label fallback=new Label();
            super.visitVarInsn(Opcodes.ALOAD,0);
            super.visitMethodInsn(Opcodes.INVOKESTATIC,PARITY,"tooltipId","(Ljava/lang/Object;)Ljava/lang/String;",false);
            super.visitInsn(Opcodes.DUP);super.visitJumpInsn(Opcodes.IFNULL,fallback);
            super.visitInsn(Opcodes.ARETURN);
            super.visitLabel(fallback);super.visitInsn(Opcodes.POP);
          }
        };
      }
    },0);
    if(hit[0]!=1)throw new IllegalStateException("Expected native frame idFor once");
    return w.toByteArray();
  }
  static byte[] instrumentPalette(byte[] bytes){
    ClassReader r=new ClassReader(bytes);ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_FRAMES|ClassWriter.COMPUTE_MAXS);
    int[] hit={0};
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] ex){
        MethodVisitor base=super.visitMethod(access,name,desc,sig,ex);
        if(!name.equals("nameForId")||!desc.equals("(Ljava/lang/String;)Ljava/lang/String;"))return base;
        hit[0]++;
        return new MethodVisitor(Opcodes.ASM7,base){
          @Override public void visitCode(){
            super.visitCode();Label fallback=new Label();
            super.visitVarInsn(Opcodes.ALOAD,0);
            super.visitMethodInsn(Opcodes.INVOKESTATIC,PARITY,"gradientName","(Ljava/lang/String;)Ljava/lang/String;",false);
            super.visitInsn(Opcodes.DUP);super.visitJumpInsn(Opcodes.IFNULL,fallback);
            super.visitInsn(Opcodes.ARETURN);
            super.visitLabel(fallback);super.visitInsn(Opcodes.POP);
          }
        };
      }
    },0);
    if(hit[0]!=1)throw new IllegalStateException("Expected native palette nameForId once");
    return w.toByteArray();
  }
  public static void main(String[] args)throws Exception{
    Path source=Path.of(args[0]),dest=Path.of(args[1]);
    byte[] raw=Files.readAllBytes(source);
    String name=new ClassReader(raw).getClassName();
    byte[] patched=switch(name){
      case NATIVE -> instrumentNative(raw);
      case FRAME -> instrumentFrame(raw);
      case PALETTE -> instrumentPalette(raw);
      default -> throw new IllegalArgumentException("Unexpected class: "+name);
    };
    Files.createDirectories(dest.getParent());Files.write(dest,patched);
    System.out.println("Patched "+name+" ("+raw.length+" -> "+patched.length+" bytes)");
  }
}
