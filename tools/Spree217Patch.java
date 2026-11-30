import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import static jdk.internal.org.objectweb.asm.Opcodes.*;

/** Surgical bytecode changes to the deployed Paper 1.21.11 SpreeCore classfiles.
 * Existing behavior is preserved except where explicitly patched. */
public class Spree217Patch {
  private static final String EXP="dev/howluma/spreecore/expansion/";
  static byte[] patch(byte[] original,String target){
    ClassReader cr=new ClassReader(original);
    ClassWriter cw=new ClassWriter(cr,ClassWriter.COMPUTE_MAXS);
    cr.accept(new ClassVisitor(ASM8,cw){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] exceptions){
        MethodVisitor next=super.visitMethod(access,name,desc,sig,exceptions);
        if(target.equals("InventoryController")&&name.equals("bypass")&&desc.endsWith(")Z")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitInsn(int opcode){
              if(opcode==IRETURN){super.visitVarInsn(ALOAD,1);super.visitMethodInsn(INVOKESTATIC,EXP+"CreativeInventoryFix","bypass","(ZLjava/lang/Object;)Z",false);}
              super.visitInsn(opcode);
            }
          };
        }
        if(target.equals("InventoryController")&&name.equals("audit")&&desc.equals("(Lorg/bukkit/entity/Player;)Z")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitCode(){
              super.visitCode();
              Label normal=new Label();
              super.visitVarInsn(ALOAD,1);
              super.visitMethodInsn(INVOKESTATIC,EXP+"CreativeInventoryFix","isCreative","(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(IFEQ,normal);
              super.visitInsn(ICONST_1);super.visitInsn(IRETURN);
              super.visitLabel(normal);super.visitFrame(F_SAME,0,null,0,null);
            }
          };
        }
        if(target.equals("RulesListener")&&
           (name.equals("onClick")||name.equals("onDrag")||name.equals("onHeld")) && desc.endsWith(")V")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitCode(){
              super.visitCode();
              Label normal=new Label();
              super.visitVarInsn(ALOAD,1);
              super.visitMethodInsn(INVOKESTATIC,EXP+"CreativeInventoryFix","isCreativeEvent","(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(IFEQ,normal);
              super.visitInsn(RETURN);
              super.visitLabel(normal);super.visitFrame(F_SAME,0,null,0,null);
            }
          };
        }
        if(target.equals("RulesListener")&&name.equals("creative")&&desc.endsWith(")V")){
          // Replace method body, rather than retaining obsolete verifier
          // frames and line labels from the original logic.
          return new MethodVisitor(ASM8){
            @Override public void visitEnd(){
              next.visitCode();next.visitInsn(RETURN);next.visitMaxs(0,3);next.visitEnd();
            }
          };
        }
        if(target.equals("SpreeUi20")&&name.equals("tierColor")&&desc.endsWith(")Ljava/lang/String;")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitInsn(int opcode){
              if(opcode==ARETURN){super.visitVarInsn(ILOAD,1);super.visitMethodInsn(INVOKESTATIC,EXP+"SpreeGlowPalette","color","(Ljava/lang/String;I)Ljava/lang/String;",false);}
              super.visitInsn(opcode);
            }
          };
        }
        if(target.equals("FinalLegendaries1868")&&name.equals("launchIce")&&desc.equals("(Lorg/bukkit/entity/Player;ZZ)V")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitInsn(int op){
              if(op==RETURN){super.visitVarInsn(ALOAD,4);super.visitMethodInsn(INVOKESTATIC,EXP+"HailstormVisuals","onShot","(Ljava/lang/Object;)V",false);}
              super.visitInsn(op);
            }
          };
        }
        if(target.equals("FinalLegendaries1868")&&name.equals("removeShot")&&desc.endsWith(")V")){
          return new MethodVisitor(ASM8,next){
            @Override public void visitCode(){super.visitCode();super.visitVarInsn(ALOAD,1);super.visitMethodInsn(INVOKESTATIC,EXP+"HailstormVisuals","onRemove","(Ljava/lang/Object;)V",false);}
          };
        }
        if(target.equals("FinalLegendaries1868")&&name.equals("rail")&&desc.equals("(Lorg/bukkit/entity/Player;)V")){
          return new MethodVisitor(ASM8,next){boolean added;
            @Override public void visitMethodInsn(int op,String owner,String method,String desc,boolean itf){
              if(!added && owner.equals("org/bukkit/Bukkit") && method.equals("getScheduler")){
                super.visitVarInsn(ALOAD,1);
                super.visitMethodInsn(INVOKESTATIC,EXP+"HailstormVisuals","beginCharge","(Ljava/lang/Object;)V",false);
                added=true;
              }
              super.visitMethodInsn(op,owner,method,desc,itf);
            }
          };
        }
        return next;
      }
    },0);
    return cw.toByteArray();
  }
  public static void main(String[] args)throws Exception{
    byte[] bytes=Files.readAllBytes(Path.of(args[0]));
    byte[] patched=patch(bytes,args[2]);
    Files.write(Path.of(args[1]),patched);
    System.out.printf("patched %s %d -> %d%n",args[2],bytes.length,patched.length);
  }
}
