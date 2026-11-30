import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
public final class BytecodeSplice {
  static final String PLUGIN="dev/howluma/spreecore/SpreeCorePlugin";
  static final String COMBAT="dev/howluma/spreecore/CombatManager";
  static final String TALENT="dev/howluma/spreecore/TalentEffects";
  static final String EXT="dev/howluma/spreecore/expansion/LegendaryExpansion";
  static byte[] patch(byte[] source,String type){
    ClassReader in=new ClassReader(source);
    ClassWriter out=new ClassWriter(in,ClassWriter.COMPUTE_MAXS);
    in.accept(new ClassVisitor(Opcodes.ASM7,out) {
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] errors){
        MethodVisitor mv=super.visitMethod(access,name,desc,signature,errors);
        if(mv==null)return null;
        final boolean install=type.equals(PLUGIN) && name.equals("onEnable") && desc.equals("()V");
        final boolean shutdown=type.equals(PLUGIN) && name.equals("onDisable") && desc.equals("()V");
        final boolean bypassMace=(type.equals(COMBAT)&&name.equals("onAttemptMaceSmash") || type.equals(TALENT)&&(name.equals("smash")||name.equals("observedSmashAttempt"))) && desc.contains("EntityAttemptSmashAttackEvent;");
        final boolean overlay=type.equals(TALENT)&&name.equals("restoreMaceOverlay")&&desc.equals("(Lorg/bukkit/entity/Player;)V");
        if(!(install||shutdown||bypassMace||overlay))return mv;
        return new MethodVisitor(Opcodes.ASM7,mv){
          @Override public void visitCode(){
            super.visitCode();
            if(bypassMace){
              Label proceed=new Label();
              super.visitVarInsn(Opcodes.ALOAD,1);
              super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"bypassMace","(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(Opcodes.IFEQ,proceed);
              super.visitInsn(Opcodes.RETURN);
              super.visitLabel(proceed);
              super.visitFrame(Opcodes.F_SAME,0,null,0,null);
            }
            if(overlay){
              Label proceed=new Label();
              super.visitVarInsn(Opcodes.ALOAD,1);
              super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"maceOverlayAllowed","(Ljava/lang/Object;)Z",false);
              super.visitJumpInsn(Opcodes.IFNE,proceed);
              super.visitInsn(Opcodes.RETURN);
              super.visitLabel(proceed);
              super.visitFrame(Opcodes.F_SAME,0,null,0,null);
            }
          }
          @Override public void visitInsn(int op){
            if(op==Opcodes.RETURN){
              if(install||shutdown){
                super.visitVarInsn(Opcodes.ALOAD,0);
                super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,install?"install":"shutdown","(Ljava/lang/Object;)V",false);
              }
            }
            super.visitInsn(op);
          }
        };
      }
    },0);
    return out.toByteArray();
  }
  public static void main(String[] args) throws Exception{
    String type=args[0];Path input=Path.of(args[1]),output=Path.of(args[2]);
    Files.createDirectories(output.getParent());
    Files.write(output,patch(Files.readAllBytes(input),type));
    System.out.println(type+" "+Files.size(input)+" -> "+Files.size(output));
  }
}