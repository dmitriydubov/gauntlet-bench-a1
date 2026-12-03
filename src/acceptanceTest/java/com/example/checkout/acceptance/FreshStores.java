package com.example.checkout.acceptance;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Stores the application uses through a port, each replaced by a new empty one before every scenario. The services
 * keep the proxy this class hands out; the proxy forwards every call to the current store.
 */
final class FreshStores {

    private final List<Runnable> resets = new CopyOnWriteArrayList<>();

    <T> T of(Class<T> port, Supplier<? extends T> empty) {
        AtomicReference<T> current = new AtomicReference<>(empty.get());
        resets.add(() -> current.set(empty.get()));
        return port.cast(Proxy.newProxyInstance(port.getClassLoader(), new Class<?>[] {port},
                (proxy, method, args) -> forward(method, current.get(), args)));
    }

    void reset() {
        resets.forEach(Runnable::run);
    }

    private static Object forward(Method method, Object store, Object[] args) throws Throwable {
        try {
            return method.invoke(store, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
