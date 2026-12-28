package dev.howluma.spreecore;

import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class SpreeReflectionFix {
    private SpreeReflectionFix() {
    }

    /** For methods that cannot be called directly: the public method that worked, per receiver class. */
    private static final ClassValue<Map<Method, Method>> REPLACEMENTS = new ClassValue<>() {
        @Override
        protected Map<Method, Method> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    public static Object invoke(Method var0, Object var1, Object[] var2) throws IllegalAccessException, InvocationTargetException {
        Map<Method, Method> known = var1 == null ? Map.of() : REPLACEMENTS.get(var1.getClass());
        Method replacement = known.isEmpty() ? null : known.get(var0);
        if (replacement != null) {
            return replacement.invoke(var1, var2);
        }

        try {
            return var0.invoke(var1, var2);
        } catch (IllegalAccessException var8) {
            Method var4 = findPublicApiMethod(var0, var1);
            if (var4 != null) {
                try {
                    Object result = var4.invoke(var1, var2);
                    known.put(var0, var4);
                    return result;
                } catch (IllegalAccessException var7) {
                }
            }

            try {
                if (var0.trySetAccessible()) {
                    return var0.invoke(var1, var2);
                }
            } catch (SecurityException | InaccessibleObjectException var6) {
            }

            throw var8;
        }
    }

    private static Method findPublicApiMethod(Method var0, Object var1) {
        return var1 == null ? null : lookup(var1.getClass(), var0.getName(), var0.getParameterTypes(), new HashSet<>());
    }

    private static Method lookup(Class<?> var0, String var1, Class<?>[] var2, Set<Class<?>> var3) {
        if (var0 != null && var3.add(var0)) {
            if (Modifier.isPublic(var0.getModifiers())) {
                try {
                    Method var4 = var0.getMethod(var1, var2);
                    if (Modifier.isPublic(var4.getDeclaringClass().getModifiers())) {
                        return var4;
                    }
                } catch (NoSuchMethodException var9) {
                }
            }

            for (Class var7 : var0.getInterfaces()) {
                Method var8 = lookup(var7, var1, var2, var3);
                if (var8 != null) {
                    return var8;
                }
            }

            return lookup(var0.getSuperclass(), var1, var2, var3);
        } else {
            return null;
        }
    }

    public static Object spawnParticle(Object var0, String var1, Object[] var2) throws ReflectiveOperationException {
        if (var0 != null && "spawnParticle".equals(var1) && var2 != null && var2.length == 8) {
            Class var3 = Class.forName("org.bukkit.World");
            Class var4 = Class.forName("org.bukkit.Particle");
            Class var5 = Class.forName("org.bukkit.Location");
            if (!var3.isInstance(var0)) {
                throw new NoSuchMethodException("spawnParticle target is not a World");
            }

            Method var6 = var3.getMethod(
                "spawnParticle", var4, var5, int.class, double.class, double.class, double.class, double.class, Object.class
            );

            try {
                return invoke(var6, var0, var2);
            } catch (InvocationTargetException var8) {
                throw new ReflectiveOperationException("spawnParticle", var8.getCause());
            }
        } else {
            throw new NoSuchMethodException("spawnParticle expected 8 arguments");
        }
    }
}
