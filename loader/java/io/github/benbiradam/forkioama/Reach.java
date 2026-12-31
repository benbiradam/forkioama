package io.github.benbiradam.forkioama;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;

/** Speaks to loaders by name: one jar runs with all of them, and what they offer has moved and been renamed over the years. */
final class Reach {
    private Reach() {}

    /** The first of these classes there is, null when there is none. */
    static Class<?> first(String... names) {
        for (String n : names) {
            try {
                return Class.forName(n, false, Reach.class.getClassLoader());
            } catch (ClassNotFoundException next) {
                // older or newer
            }
        }
        return null;
    }

    /** A static field, or null. */
    static Object field(Class<?> of, String name) {
        try {
            return of.getField(name).get(null);
        } catch (ReflectiveOperationException none) {
            return null;
        }
    }

    /** Calls the first public method that has one of these names and takes that many things; static ones with null for the object. */
    static Object call(Class<?> of, Object on, String names, Object... with) {
        for (String name : names.split("\\|")) {
            for (Method m : of.getMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != with.length || !fits(m.getParameterTypes(), with)) continue;
                try {
                    m.trySetAccessible();
                    return m.invoke(on, with);
                } catch (InvocationTargetException e) {
                    throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException(of.getName() + " has no " + names);
    }

    /** The same on an object. */
    static Object ask(Object on, String names, Object... with) {
        return call(on.getClass(), on, names, with);
    }

    static boolean has(Class<?> of, String name) {
        for (Method m : of.getMethods()) if (m.getName().equals(name)) return true;
        return false;
    }

    private static boolean fits(Class<?>[] wanted, Object[] with) {
        for (int i = 0; i < with.length; i++) {
            Class<?> w = wanted[i];
            if (w.isPrimitive() ? !(with[i] instanceof Boolean && w == boolean.class) : with[i] != null && !w.isInstance(with[i])) return false;
        }
        return true;
    }

    /** What one does when an interface with a single method is called. */
    interface Answer {
        Object to(Object[] with);
    }

    static Object proxy(Class<?> type, Answer answer) {
        InvocationHandler h = (self, method, with) -> switch (method.getName()) {
            case "hashCode" -> System.identityHashCode(self);
            case "equals" -> self == with[0];
            case "toString" -> "Forkioama";
            default -> answer.to(with);
        };
        return Proxy.newProxyInstance(Reach.class.getClassLoader(), new Class<?>[] {type}, h);
    }

    /** Listens on a bus of Forge or NeoForge as they were up to Forge 55 and still are in NeoForge. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void listen(Object bus, String busType, String priorityType, Class<?> event, Consumer<Object> then) {
        Class priority = first(priorityType);
        call(first(busType), bus, "addListener", Enum.valueOf(priority, "NORMAL"), false, event, then);
    }
}
