package meteordevelopment.meteorclient.systems.modules.misc;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

import java.lang.reflect.Method;

/**
 * Minecraft sürüm değişikliklerinde derleme hatası vermeden Options ayarlarını okuyup yazmak için
 * hafif bir yardımcı sınıf.
 */
final class OptionAccess {
    private OptionAccess() {}

    @SuppressWarnings("unchecked")
    static <T> OptionInstance<T> getOption(Options options, String methodName) {
        if (options == null) return null;
        try {
            Method m = options.getClass().getMethod(methodName);
            Object res = m.invoke(options);
            if (res instanceof OptionInstance<?> opt) {
                return (OptionInstance<T>) opt;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    static Integer getInt(Options options, String methodName) {
        OptionInstance<Integer> opt = getOption(options, methodName);
        return opt != null ? opt.get() : null;
    }

    static void setInt(Options options, String methodName, int value) {
        OptionInstance<Integer> opt = getOption(options, methodName);
        if (opt != null) {
            try { opt.set(value); } catch (Throwable ignored) {}
        }
    }

    static Boolean getBool(Options options, String methodName) {
        OptionInstance<Boolean> opt = getOption(options, methodName);
        return opt != null ? opt.get() : null;
    }

    static void setBool(Options options, String methodName, boolean value) {
        OptionInstance<Boolean> opt = getOption(options, methodName);
        if (opt != null) {
            try { opt.set(value); } catch (Throwable ignored) {}
        }
    }

    static Double getDouble(Options options, String methodName) {
        OptionInstance<Double> opt = getOption(options, methodName);
        return opt != null ? opt.get() : null;
    }

    static void setDouble(Options options, String methodName, double value) {
        OptionInstance<Double> opt = getOption(options, methodName);
        if (opt != null) {
            try { opt.set(value); } catch (Throwable ignored) {}
        }
    }

    static Object getObject(Options options, String methodName) {
        OptionInstance<Object> opt = getOption(options, methodName);
        return opt != null ? opt.get() : null;
    }

    static void setObject(Options options, String methodName, Object value) {
        OptionInstance<Object> opt = getOption(options, methodName);
        if (opt != null && value != null) {
            try { opt.set(value); } catch (Throwable ignored) {}
        }
    }

    static void setEnumByName(Options options, String methodName, String enumName) {
        OptionInstance<Object> opt = getOption(options, methodName);
        if (opt == null) return;
        Object cur = opt.get();
        if (cur instanceof Enum<?> e) {
            try {
                @SuppressWarnings({"rawtypes", "unchecked"})
                Enum<?> target = Enum.valueOf((Class<Enum>) e.getDeclaringClass(), enumName);
                opt.set(target);
            } catch (Throwable ignored) {}
        }
    }
}
