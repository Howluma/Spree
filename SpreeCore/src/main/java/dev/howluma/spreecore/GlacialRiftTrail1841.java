package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.logging.Logger;

public final class GlacialRiftTrail1841 {
    private static final Logger LOG = Logger.getLogger("SpreeCore");
    private static final Set<String> WARNED = new HashSet<>();
    private static final WeakHashMap<Object, Object> LAST = new WeakHashMap<>();
    private static Field endsField;
    private static Field nodesField;
    private static Field expiryField;

    private GlacialRiftTrail1841() {
    }

    private static Field expose(Class<?> var0, String var1) throws ReflectiveOperationException {
        Field var2 = var0.getDeclaredField(var1);
        var2.setAccessible(true);
        return var2;
    }

    public static void pin(Object var0) {
        try {
            if (var0 == null) {
                return;
            }

            if (endsField == null) {
                endsField = expose(var0.getClass(), "endsAt");
                nodesField = expose(var0.getClass(), "nodes");
            }

            long var1 = endsField.getLong(var0);
            if (!(nodesField.get(var0) instanceof Deque var4 && !var4.isEmpty())) {
                return;
            }

            Object var5 = LAST.get(var0);
            Object var6 = var4.peekLast();
            if (expiryField == null) {
                expiryField = expose(var6.getClass(), "expires");
            }

            Iterator var7 = var4.descendingIterator();

            while (var7.hasNext()) {
                Object var8 = var7.next();
                if (expiryField.getLong(var8) != var1) {
                    expiryField.setLong(var8, var1);
                }

                if (var8 == var5) {
                    break;
                }
            }

            LAST.put(var0, var6);
        } catch (ReflectiveOperationException | RuntimeException var9) {
            String var2 = var9.getClass().getSimpleName();
            if (WARNED.add(var2)) {
                LOG.warning("[GlacialRift] Could not pin trail to cast duration: " + var9);
            }
        }
    }
}
