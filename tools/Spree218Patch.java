import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Minimal patch to SpreeCore 2.1.7 native event/glow/color handlers. */
public class Spree218Patch {
  static final String EXP="dev/howluma/spreecore/expansion/";
  static byte[] patch(byte[] data,String target){
    ClassReader reader=new ClassReader(data);
    ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
    reader.accept(new ClassVisitor(ASM8,writer){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] exceptions){
        MethodVisitor downstream=super.visitMethod(access,name,desc,signature,exceptions);
        if(target.equals("FinalLegendaries1868") &&
           ((name.equals("swap")&&desc.equals("(Lorg/bukkit/event/player/PlayerSwapHandItemsEvent;)V")) ||
            (name.equals("fire")&&desc.equals("(Lorg/bukkit/event/player/PlayerInteractEvent;)V")))){
          String handler=name.equals("swap")?"nativeSwap":"nativeInteract";
          return new MethodVisitor(ASM8,downstream){
            @Override public void visitCode(){
              super.visitCode();
              Label legacy=new Label();
              super.visitVarInsn(ALOAD,1);
              super.visitMethodInsn(INVOKESTATIC,EXP+"LegendaryExpansion",handler,"(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(IFEQ,legacy);
              super.visitInsn(RETURN);
              super.visitLabel(legacy);super.visitFrame(F_SAME,0,null,0,null);
            }
          };
        }
        if(target.equals("LegendaryManager") &&
           ((name.equals("damage") && desc.equals("(Lorg/bukkit/event/entity/EntityDamageByEntityEvent;)V")) ||
            (name.equals("shot") && desc.equals("(Lorg/bukkit/event/entity/EntityShootBowEvent;)V")))){
          String handler=name.equals("damage")?"nativeDamage":"nativeShoot";
          return new MethodVisitor(ASM8,downstream){
            @Override public void visitCode(){
              super.visitCode();
              Label legacy=new Label();
              super.visitVarInsn(ALOAD,1);
              super.visitMethodInsn(INVOKESTATIC,EXP+"LegendaryExpansion",handler,"(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(IFEQ,legacy);
              super.visitInsn(RETURN);
              super.visitLabel(legacy);super.visitFrame(F_SAME,0,null,0,null);
            }
          };
        }
        if(target.equals("LegendaryNamePalette") &&
           name.equals("nameForId") && desc.equals("(Ljava/lang/String;)Ljava/lang/String;")){
          return new MethodVisitor(ASM8,downstream){
            @Override public void visitInsn(int opcode){
              if(opcode==ARETURN){
                // Stack already contains original native gradient name.
                super.visitVarInsn(ALOAD,0);
                super.visitMethodInsn(INVOKESTATIC,EXP+"LegendaryVisualParity","nameForType",
                  "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;",false);
              }
              super.visitInsn(opcode);
            }
          };
        }
        if(target.equals("LegendaryDropGlow1845") && name.equals("<clinit>")){
          return new MethodVisitor(ASM8,downstream){
            @Override public void visitInsn(int opcode){
              if(opcode==RETURN){
                String owner="dev/howluma/spreecore/LegendaryDropGlow1845";
                super.visitFieldInsn(GETSTATIC,owner,"COLORS","Ljava/util/Map;");
                super.visitFieldInsn(GETSTATIC,owner,"TEAM_NAMES","Ljava/util/Map;");
                super.visitMethodInsn(INVOKESTATIC,EXP+"LegendaryVisualParity","extendDropGlowColors",
                  "(Ljava/util/Map;Ljava/util/Map;)V",false);
              }
              super.visitInsn(opcode);
            }
          };
        }
        return downstream;
      }
    },0);
    return writer.toByteArray();
  }
  public static void main(String[] args)throws Exception{
    byte[] original=Files.readAllBytes(Path.of(args[0]));
    byte[] updated=patch(original,args[2]);
    Files.write(Path.of(args[1]),updated);
    System.out.printf("%s: %d -> %d bytes%n",args[2],original.length,updated.length);
  }
}
