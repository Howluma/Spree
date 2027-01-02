package dev.howluma.spreecore;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remembers the methods and fields that the reflective helpers look up. Class.getMethods() copies every method of the
 * class each time, which used to take most of SpreeCore's time per tick.
 */
public final class MethodCache {
    private static final Method[] NONE = new Method[0];
    private static final ClassValue<Map<String, Method[]>> PUBLIC = new ClassValue<>() {
        @Override
        protected Map<String, Method[]> computeValue(Class<?> type) {
            return byName(type.getMethods());
        }
    };
    private static final ClassValue<Map<String, Method[]>> DECLARED = new ClassValue<>() {
        @Override
        protected Map<String, Method[]> computeValue(Class<?> type) {
            return byName(type.getDeclaredMethods());
        }
    };
    private static final ClassValue<Map<String, Field>> FIELDS = new ClassValue<>() {
        @Override
        protected Map<String, Field> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    private static final Map<String, Class<?>> TYPES = new ConcurrentHashMap<>();

    private MethodCache() {
    }

    private static Map<String, Method[]> byName(Method[] methods) {
        Map<String, List<Method>> lists = new HashMap<>();

        for (Method method : methods) {
            lists.computeIfAbsent(method.getName(), name -> new ArrayList<>(2)).add(method);
        }

        Map<String, Method[]> result = new HashMap<>();
        lists.forEach((name, list) -> result.put(name, list.toArray(Method[]::new)));
        return result;
    }

    /** The methods with this name from Class.getMethods(), in the same order. Do not change the array. */
    public static Method[] named(Class<?> type, String name) {
        return PUBLIC.get(type).getOrDefault(name, NONE);
    }

    /** The methods with this name from Class.getDeclaredMethods(), in the same order. Do not change the array. */
    public static Method[] declared(Class<?> type, String name) {
        return DECLARED.get(type).getOrDefault(name, NONE);
    }

    /** Class.forName(name), remembered. */
    public static Class<?> type(String name) throws ClassNotFoundException {
        Class<?> type = TYPES.get(name);
        if (type == null) {
            type = Class.forName(name);
            TYPES.put(name, type);
        }

        return type;
    }

    /** Class.getField(name) without the copy. */
    public static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Map<String, Field> known = FIELDS.get(type);
        Field field = known.get(name);
        if (field == null) {
            field = type.getField(name);
            known.put(name, field);
        }

        return field;
    }
}
