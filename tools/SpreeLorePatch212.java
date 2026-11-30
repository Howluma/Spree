import jdk.internal.org.objectweb.asm.*;
import java.nio.file.*;
import java.util.*;

/** Replace competing legacy lore generation paths with one canonical renderer. */
public final class SpreeLorePatch212 {
  private static final String U="dev/howluma/spreecore/expansion/UnifiedLegendaryLore";
  private static final String TYPE="dev/howluma/spreecore/LegendaryType";
  private static final String LIST="Ljava/util/List;";
  private static final String OBJECT="Ljava/lang/Object;";
  private static final String RENDER="("+OBJECT+"IZ"+OBJECT+")"+LIST;
  private static final String RENDER_FALLBACK="("+LIST+OBJECT+"IZ"+OBJECT+")"+LIST;
  private static final String MANAGER="dev/howluma/spreecore/LegendaryManager";
  private static final String PLUGIN="dev/howluma/spreecore/SpreeCorePlugin";
  private static MethodVisitor begin(ClassVisitor v,int access,String name,String desc,String sig,String[] except){
    MethodVisitor m=v.visitMethod(access,name,desc,sig,except);m.visitCode();return m;
  }
  private static boolean patch(String owner,String name,String desc){
    if(owner.equals(MANAGER))return name.equals("buildLore") && desc.equals("(L"+TYPE+";Z)"+LIST);
    if(owner.equals("dev/howluma/spreecore/LegendaryLore1841"))return switch(name){
      case "forItem","forItemOriginal1853"->desc.equals("("+OBJECT+"I"+OBJECT+")"+LIST);
      case "replaceMigratedLore"->desc.equals("("+LIST+OBJECT+"I"+OBJECT+")"+LIST);
      case "replaceCreatedLore","replaceCreatedLoreOriginal1853"->desc.equals("("+LIST+OBJECT+OBJECT+"Z)"+LIST);
      default->false;
    };
    if(owner.equals("dev/howluma/spreecore/FinalLegendaries1868"))return name.equals("lore") && desc.equals("("+LIST+OBJECT+"IZ)"+LIST);
    return false;
  }
  public static void main(String[] args)throws Exception{
    Path in=Path.of(args[0]),out=Path.of(args[1]);
    ClassReader reader=new ClassReader(Files.readAllBytes(in));String name=reader.getClassName();
    int[] replaced={0};
    ClassWriter writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
    reader.accept(new ClassVisitor(Opcodes.ASM7,writer){
      @Override public MethodVisitor visitMethod(int access,String method,String desc,String sig,String[] except){
        if(!patch(name,method,desc))return super.visitMethod(access,method,desc,sig,except);
        replaced[0]++;
        MethodVisitor m=super.visitMethod(access,method,desc,sig,except);
        m.visitCode();
        boolean fallback = name.equals("dev/howluma/spreecore/FinalLegendaries1868")
            || method.equals("replaceCreatedLore") || method.equals("replaceCreatedLoreOriginal1853")
            || method.equals("replaceMigratedLore");
        if(fallback)m.visitVarInsn(Opcodes.ALOAD,0);
        switch(name){
          case MANAGER -> {
            m.visitVarInsn(Opcodes.ALOAD,1);m.visitInsn(Opcodes.ICONST_0);m.visitVarInsn(Opcodes.ILOAD,2);
            m.visitVarInsn(Opcodes.ALOAD,0);
            m.visitFieldInsn(Opcodes.GETFIELD,MANAGER,"plugin","L"+PLUGIN+";");
          }
          case "dev/howluma/spreecore/LegendaryLore1841" -> {
            switch(method){
              case "forItem","forItemOriginal1853" -> {
                m.visitVarInsn(Opcodes.ALOAD,0);m.visitVarInsn(Opcodes.ILOAD,1);
                m.visitInsn(Opcodes.ICONST_0);m.visitVarInsn(Opcodes.ALOAD,2);
              }
              case "replaceMigratedLore" -> {
                m.visitVarInsn(Opcodes.ALOAD,1);m.visitVarInsn(Opcodes.ILOAD,2);
                m.visitInsn(Opcodes.ICONST_0);m.visitVarInsn(Opcodes.ALOAD,3);
              }
              case "replaceCreatedLore","replaceCreatedLoreOriginal1853" -> {
                m.visitVarInsn(Opcodes.ALOAD,2);m.visitInsn(Opcodes.ICONST_0);
                m.visitVarInsn(Opcodes.ILOAD,3);m.visitVarInsn(Opcodes.ALOAD,1);
              }
              default -> throw new IllegalStateException(method);
            }
          }
          case "dev/howluma/spreecore/FinalLegendaries1868" -> {
            m.visitVarInsn(Opcodes.ALOAD,1);m.visitVarInsn(Opcodes.ILOAD,2);
            m.visitVarInsn(Opcodes.ILOAD,3);m.visitInsn(Opcodes.ACONST_NULL);
          }
          default->throw new IllegalArgumentException(name);
        }
        m.visitMethodInsn(Opcodes.INVOKESTATIC,U,fallback?"renderOrOriginal":"render",
          fallback?RENDER_FALLBACK:RENDER,false);
        m.visitInsn(Opcodes.ARETURN);
        m.visitMaxs(0,0);m.visitEnd();
        return null; // consume the original implementation, not merely prepend a cosmetic format.
      }
    },0);
    if(replaced[0]<1)throw new IllegalStateException("No matching lore methods patched in "+name);
    Files.createDirectories(out.getParent());Files.write(out,writer.toByteArray());
    new ClassReader(writer.toByteArray()).accept(new ClassVisitor(Opcodes.ASM7){},ClassReader.SKIP_CODE);
    System.out.println(name+" unified lore entry points="+replaced[0]+" size="+writer.toByteArray().length);
  }
}