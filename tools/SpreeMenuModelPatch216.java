import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;

/** Retain the native /legendary menu; decorate every icon after the original renderer. */
public final class SpreeMenuModelPatch216 {
  static final String TARGET="dev/howluma/spreecore/SpreeVisualBridge";
  static final String EXT="dev/howluma/spreecore/expansion/LegendaryExpansion";
  public static void main(String[] args)throws Exception{
    byte[] source=Files.readAllBytes(Path.of(args[0]));
    ClassReader reader=new ClassReader(source);
    if(!TARGET.equals(reader.getClassName()))throw new IllegalArgumentException(reader.getClassName());
    ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
    int[] methods={0},returns={0};
    reader.accept(new ClassVisitor(Opcodes.ASM7,writer){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String sig,String[] exceptions){
        MethodVisitor next=super.visitMethod(access,name,desc,sig,exceptions);
        if(!name.equals("finishLegendaryMenu")||!desc.equals("(Ljava/lang/Object;Ljava/lang/Object;)V"))return next;
        methods[0]++;
        return new MethodVisitor(Opcodes.ASM7,next){
          @Override public void visitInsn(int opcode){
            if(opcode==Opcodes.RETURN){
              returns[0]++;
              super.visitVarInsn(Opcodes.ALOAD,0);
              super.visitVarInsn(Opcodes.ALOAD,1);
              super.visitMethodInsn(Opcodes.INVOKESTATIC,EXT,"refreshLegendaryMenu","(Ljava/lang/Object;Ljava/lang/Object;)V",false);
            }
            super.visitInsn(opcode);
          }
        };
      }
    },0);
    if(methods[0]!=1||returns[0]<1)throw new IllegalStateException("Missing native menu finish hook");
    Path output=Path.of(args[1]);Files.createDirectories(output.getParent());Files.write(output,writer.toByteArray());
    System.out.println("Menu hook: "+methods[0]+" method, "+returns[0]+" returns");
  }
}
