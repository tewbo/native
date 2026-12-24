package org.example;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static java.lang.foreign.ValueLayout.*;

public final class Native {
    private static final Map<Class<?>, MemoryLayout> LAYOUTS = Map.of(
            int.class, JAVA_INT,
            long.class, JAVA_LONG,
            float.class, JAVA_FLOAT,
            double.class, JAVA_DOUBLE);

    private Native() {
    }

    public static <T> T load(String libraryName, Class<T> interfaceType) {
        if (!interfaceType.isInterface()) {
            throw new IllegalArgumentException(interfaceType.getName() + " is not an interface");
        }

        SymbolLookup library = openLibrary(libraryName);
        Map<Method, MethodHandle> handles = new HashMap<>();
        for (Method method : interfaceType.getMethods()) {
            if (Modifier.isAbstract(method.getModifiers())) {
                handles.put(method, bind(library, libraryName, method));
            }
        }

        Object proxy = Proxy.newProxyInstance(
                interfaceType.getClassLoader(),
                new Class<?>[]{interfaceType},
                new NativeInvocationHandler(interfaceType, libraryName, handles));
        return interfaceType.cast(proxy);
    }

    private static SymbolLookup openLibrary(String libraryName) {
        try {
            return SymbolLookup.libraryLookup(libraryName, Arena.global());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Cannot load library '" + libraryName + "'", e);
        }
    }

    private static MethodHandle bind(SymbolLookup library, String libraryName, Method method) {
        FunctionDescriptor descriptor = describe(method);
        String functionName = nativeName(method);
        var address = library.find(functionName).orElseThrow(() -> new IllegalArgumentException(
                "Function '" + functionName + "' not found in library '" + libraryName + "'"));
        return Linker.nativeLinker().downcallHandle(address, descriptor);
    }

    private static String nativeName(Method method) {
        NativeName annotation = method.getAnnotation(NativeName.class);
        return annotation == null ? method.getName() : annotation.value();
    }

    private static FunctionDescriptor describe(Method method) {
        MemoryLayout[] arguments = Arrays.stream(method.getParameterTypes())
                .map(type -> layoutOf(type, method))
                .toArray(MemoryLayout[]::new);
        Class<?> returnType = method.getReturnType();
        return returnType == void.class
                ? FunctionDescriptor.ofVoid(arguments)
                : FunctionDescriptor.of(layoutOf(returnType, method), arguments);
    }

    private static MemoryLayout layoutOf(Class<?> type, Method method) {
        MemoryLayout layout = LAYOUTS.get(type);
        if (layout == null) {
            throw new IllegalArgumentException(
                    "Unsupported type " + type.getTypeName() + " in method " + method.getName());
        }
        return layout;
    }
}
