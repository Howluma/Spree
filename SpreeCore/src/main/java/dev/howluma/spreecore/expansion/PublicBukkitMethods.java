package dev.howluma.spreecore.expansion;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class PublicBukkitMethods {
    private static final Map<PublicBukkitMethods.Signature, Method> CACHE = new ConcurrentHashMap<>();

    private PublicBukkitMethods() {
    }

    public static Object call(Object var0, String var1, Object... var2) throws Exception {
        if (ParticleCalls.accepts(var0, var1, var2)) {
            return ParticleCalls.spawn(var0, var1, var2);
        } else if (var0 == null) {
            throw new IllegalArgumentException("null receiver for " + var1);
        } else {
            return invoke(var0.getClass(), var0, var1, var2, false);
        }
    }

    public static Object staticCall(Class<?> var0, String var1, Object... var2) throws Exception {
        return invoke(var0, null, var1, var2, true);
    }

    private static Object invoke(Class<?> var0, Object var1, String var2, Object[] var3, boolean var4) throws Exception {
        ArrayList var5 = new ArrayList(var3.length);

        for (Object var9 : var3) {
            var5.add(var9 == null ? PublicBukkitMethods.Missing.class : var9.getClass());
        }

        PublicBukkitMethods.Signature var12 = new PublicBukkitMethods.Signature(var0, var2, List.copyOf(var5), var4);
        Method var13 = CACHE.get(var12);
        if (var13 == null) {
            var13 = find(var0, var1, var2, var3, var4);
            CACHE.putIfAbsent(var12, var13);
        }

        try {
            return var13.invoke(var1, var3);
        } catch (InvocationTargetException var11) {
            Throwable var14 = var11.getCause();
            if (var14 instanceof Exception var15) {
                throw var15;
            } else if (var14 instanceof Error var10) {
                throw var10;
            } else {
                throw new RuntimeException(var14);
            }
        }
    }

    private static Method find(Class<?> var0, Object var1, String var2, Object[] var3, boolean var4) throws Exception {
        ArrayList<Method> var5 = new ArrayList<>();

        for (Method var9 : var0.getMethods()) {
            if (var9.getName().equals(var2)
                && var9.getParameterCount() == var3.length
                && (!var4 || Modifier.isStatic(var9.getModifiers()))
                && matches(var9, var3)) {
                var5.add(var9);
            }
        }

        var5.sort(
            Comparator.comparingInt(
                var0x -> (var0x.isBridge() ? 8 : 0)
                    + (var0x.isSynthetic() ? 4 : 0)
                    + (!Modifier.isPublic(var0x.getDeclaringClass().getModifiers()) ? 2 : 0)
            )
        );

        for (Method var12 : var5) {
            if (accessible(var12, var1)) {
                return var12;
            }

            Method var13 = publicSupertypeMethod(var0, var12, var1);
            if (var13 != null) {
                return var13;
            }

            try {
                if (var12.trySetAccessible() && accessible(var12, var1)) {
                    return var12;
                }
            } catch (RuntimeException var10) {
            }
        }

        throw new NoSuchMethodException(var0.getName() + "." + var2 + Arrays.toString(var3));
    }

    private static boolean matches(Method var0, Object[] var1) {
        Class[] var2 = var0.getParameterTypes();

        for (int var3 = 0; var3 < var2.length; var3++) {
            if (var1[var3] == null) {
                if (var2[var3].isPrimitive()) {
                    return false;
                }
            } else {
                Class var4 = var2[var3];
                if (var4.isPrimitive()) {
                    var4 = switch (var4.getName()) {
                        case "boolean" -> Boolean.class;
                        case "byte" -> Byte.class;
                        case "short" -> Short.class;
                        case "char" -> Character.class;
                        case "int" -> Integer.class;
                        case "long" -> Long.class;
                        case "float" -> Float.class;
                        case "double" -> Double.class;
                        default -> var4;
                    };
                }

                if (!var4.isInstance(var1[var3])) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean accessible(Method var0, Object var1) {
        try {
            return var0.canAccess(var1);
        } catch (RuntimeException var3) {
            return false;
        }
    }

    private static Method publicSupertypeMethod(Class<?> var0, Method var1, Object var2) {
        ArrayDeque var3 = new ArrayDeque();
        HashSet var4 = new HashSet();
        var3.add(var0);

        while (!var3.isEmpty()) {
            Class var5 = (Class)var3.removeFirst();
            if (var4.add(var5)) {
                if (Modifier.isPublic(var5.getModifiers())) {
                    try {
                        Method var6 = var5.getMethod(var1.getName(), var1.getParameterTypes());
                        if (!var6.isBridge() && accessible(var6, var2)) {
                            return var6;
                        }
                    } catch (NoSuchMethodException var10) {
                    }
                }

                for (Class var9 : var5.getInterfaces()) {
                    var3.addLast(var9);
                }

                if (var5.getSuperclass() != null) {
                    var3.addLast(var5.getSuperclass());
                }
            }
        }

        return null;
    }

    private static final class Missing {
    }

    private record Signature(Class<?> owner, String name, List<Class<?>> arguments, boolean isStatic) {
    }
}
