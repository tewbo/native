package org.example;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.util.Map;

final class NativeInvocationHandler implements InvocationHandler {
    private static final Object[] NO_ARGUMENTS = {};

    private final Class<?> interfaceType;
    private final String libraryName;
    private final Map<Method, MethodHandle> handles;

    NativeInvocationHandler(Class<?> interfaceType, String libraryName, Map<Method, MethodHandle> handles) {
        this.interfaceType = interfaceType;
        this.libraryName = libraryName;
        this.handles = Map.copyOf(handles);
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if (method.getDeclaringClass() == Object.class) {
            return invokeObjectMethod(proxy, method, args);
        }
        if (method.isDefault()) {
            return InvocationHandler.invokeDefault(proxy, method, args);
        }
        return handles.get(method).invokeWithArguments(args == null ? NO_ARGUMENTS : args);
    }

    private Object invokeObjectMethod(Object proxy, Method method, Object[] args) {
        return switch (method.getName()) {
            case "toString" -> interfaceType.getSimpleName() + "[" + libraryName + "]";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> throw new IllegalStateException("Unexpected method " + method);
        };
    }
}
