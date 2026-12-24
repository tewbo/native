package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeTest {
    private static final String EXAMPLE = System.getProperty("example.library");
    private static final String LIBM = "libm.so.6";
    private static final String LIBC = "libc.so.6";

    interface MathLibrary {
        double sqrt(double x);

        double pow(double x, double y);

        double hypot(double x, double y);
    }

    interface StandardLibrary {
        @NativeName("getpid")
        int getProcessId();

        @NativeName("abs")
        int absoluteValue(int value);
    }

    interface ExampleLibrary {
        double calculate(int a, double b, float c);

        long identity64(long value);

        float half(float value);

        @NativeName("store_value")
        void storeValue(int value);

        @NativeName("read_value")
        int readValue();
    }

    interface ExtendedMathLibrary extends MathLibrary {
        double cbrt(double x);

        default double fourthRoot(double x) {
            return sqrt(sqrt(x));
        }

        static double half(double x) {
            return x / 2;
        }
    }

    interface MissingFunction {
        int no_such_function();
    }

    interface UnsupportedArgument {
        @NativeName("ascii_length")
        long length(String text);
    }

    interface UnsupportedResult {
        @NativeName("read_value")
        boolean readValue();
    }

    @Test
    void bindsFunctionsByMethodName() {
        MathLibrary math = Native.load(LIBM, MathLibrary.class);

        assertEquals(4.0, math.sqrt(16));
        assertEquals(1024.0, math.pow(2, 10));
        assertEquals(5.0, math.hypot(3, 4));
    }

    @Test
    void bindsFunctionsByNativeName() {
        StandardLibrary libc = Native.load(LIBC, StandardLibrary.class);

        assertEquals(42, libc.absoluteValue(-42));
        assertEquals(ProcessHandle.current().pid(), libc.getProcessId());
    }

    @Test
    void convertsAllSupportedTypes() {
        ExampleLibrary example = Native.load(EXAMPLE, ExampleLibrary.class);

        assertEquals(16.0, example.calculate(2, 3.5, 4.0f));
        assertEquals(5_000_000_000L, example.identity64(5_000_000_000L));
        assertEquals(-1.25f, example.half(-2.5f));
    }

    @Test
    void callsVoidFunctionsAndFunctionsWithoutArguments() {
        ExampleLibrary example = Native.load(EXAMPLE, ExampleLibrary.class);

        example.storeValue(17);
        assertEquals(17, example.readValue());
        example.storeValue(-3);
        assertEquals(-3, example.readValue());
    }

    @Test
    void usesSeveralLibrariesTogether() {
        MathLibrary math = Native.load(LIBM, MathLibrary.class);
        StandardLibrary libc = Native.load(LIBC, StandardLibrary.class);
        ExampleLibrary example = Native.load(EXAMPLE, ExampleLibrary.class);

        for (int i = 1; i <= 1000; i++) {
            assertEquals(i, math.sqrt((double) i * i));
            assertEquals(i, libc.absoluteValue(-i));
            assertEquals(i, example.identity64(i));
        }
    }

    @Test
    void supportsInheritedDefaultAndStaticMethods() {
        ExtendedMathLibrary math = Native.load(LIBM, ExtendedMathLibrary.class);

        assertEquals(3.0, math.cbrt(27), 1e-12);
        assertEquals(4.0, math.sqrt(16));
        assertEquals(2.0, math.fourthRoot(16));
    }

    @Test
    void supportsObjectMethods() {
        MathLibrary first = Native.load(LIBM, MathLibrary.class);
        MathLibrary second = Native.load(LIBM, MathLibrary.class);

        assertEquals("MathLibrary[libm.so.6]", first.toString());
        assertEquals(first, first);
        assertNotEquals(first, second);
        assertEquals(first.hashCode(), first.hashCode());
    }

    @Test
    void rejectsNonInterface() {
        assertLoadFails(LIBM, String.class, "java.lang.String is not an interface");
    }

    @Test
    void rejectsMissingLibrary() {
        var error = assertLoadFails("libmissing.so", MathLibrary.class, "Cannot load library 'libmissing.so'");
        assertNotNull(error.getCause());
    }

    @Test
    void rejectsMissingFunction() {
        assertLoadFails(EXAMPLE, MissingFunction.class, "Function 'no_such_function' not found");
    }

    @Test
    void rejectsUnsupportedTypes() {
        assertLoadFails(EXAMPLE, UnsupportedArgument.class, "Unsupported type java.lang.String in method length");
        assertLoadFails(EXAMPLE, UnsupportedResult.class, "Unsupported type boolean in method readValue");
    }

    private static IllegalArgumentException assertLoadFails(String library, Class<?> type, String message) {
        var error = assertThrows(IllegalArgumentException.class, () -> Native.load(library, type));
        assertTrue(error.getMessage().contains(message), error.getMessage());
        return error;
    }
}
