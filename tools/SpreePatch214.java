import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;

/** Minimal overlays on existing 2.1.3 classes (Paper 1.21.11). */
public final class SpreePatch214 {
  private static final String MODEL="dev/howluma/spreecore/ModelData";
  private static final String TYPE="dev/howluma/spreecore/LegendaryType";
  private static final String LORE="dev/howluma/spreecore/expansion/UnifiedLegendaryLore";
  private static byte[] patchModelData(byte[] data){
    ClassReader r=new ClassReader(data);
    ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    int[] methods={0}, returns={0};
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] ex){
        MethodVisitor base=super.visitMethod(access,name,desc,signature,ex);
        if(!name.equals("apply")||!desc.equals("(Lorg/bukkit/inventory/meta/ItemMeta;Ljava/lang/String;I)Z"))return base;
        methods[0]++;
        return new MethodVisitor(Opcodes.ASM7,base){
          @Override public void visitInsn(int op){
            if(op==Opcodes.IRETURN){
              returns[0]++;
              // Original boolean result remains on stack while we apply item model, glint, flags.
              super.visitVarInsn(Opcodes.ALOAD,1);
              super.visitVarInsn(Opcodes.ALOAD,2);
              super.visitMethodInsn(Opcodes.INVOKESTATIC,LORE,"decorateNativeModel","(Ljava/lang/Object;Ljava/lang/String;)V",false);
            }
            super.visitInsn(op);
          }
        };
      }
    },0);
    if(methods[0]!=1||returns[0]<2)throw new IllegalStateException("Unexpected ModelData.apply bytecode: "+Arrays.toString(methods)+" returns "+returns[0]);
    return w.toByteArray();
  }
  private static byte[] patchMaterials(byte[] data){
    ClassReader r=new ClassReader(data);
    ClassWriter w=new ClassWriter(r,ClassWriter.COMPUTE_MAXS);
    int[] fields={0};
    r.accept(new ClassVisitor(Opcodes.ASM7,w){
      @Override public MethodVisitor visitMethod(int access,String name,String desc,String signature,String[] ex){
        MethodVisitor base=super.visitMethod(access,name,desc,signature,ex);
        if(!name.equals("<clinit>"))return base;
        return new MethodVisitor(Opcodes.ASM7,base){
          @Override public void visitFieldInsn(int opcode,String owner,String field,String descriptor){
            if(opcode==Opcodes.GETSTATIC && owner.equals("org/bukkit/Material") && field.equals("NETHERITE_SPEAR")){
              field="COPPER_SPEAR";fields[0]++;
            } else if(opcode==Opcodes.GETSTATIC && owner.equals("org/bukkit/Material") && field.equals("NETHERITE_SWORD")){
              field="COPPER_SWORD";fields[0]++;
            }
            super.visitFieldInsn(opcode,owner,field,descriptor);
          }
        };
      }
    },0);
    if(fields[0]!=3)throw new IllegalStateException("Expected exactly 3 new legendary material replacements, got "+fields[0]);
    return w.toByteArray();
  }
  public static void main(String[] args)throws Exception{
    Path input=Path.of(args[0]),out=Path.of(args[1]);
    String klass=new ClassReader(Files.readAllBytes(input)).getClassName();
    byte[] patched=switch(klass){case MODEL->patchModelData(Files.readAllBytes(input));case TYPE->patchMaterials(Files.readAllBytes(input));default->throw new IllegalArgumentException(klass);};
    Files.createDirectories(out.getParent());Files.write(out,patched);
    System.out.println("Patched "+klass+" to "+out+" ("+patched.length+" bytes)");
  }
}
