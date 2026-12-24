package org.example;

public class Main {
    interface ExampleLibrary {
        double calculate(int a, double b, float c);
    }

    interface MathLibrary {
        double sqrt(double x);

        double hypot(double x, double y);
    }

    interface StandardLibrary {
        @NativeName("getpid")
        int getProcessId();
    }

    public static void main(String[] args) {
        ExampleLibrary example = Native.load(System.getProperty("example.library"), ExampleLibrary.class);
        MathLibrary math = Native.load("libm.so.6", MathLibrary.class);
        StandardLibrary libc = Native.load("libc.so.6", StandardLibrary.class);

        System.out.println("calculate(2, 3.5, 4.0f) = " + example.calculate(2, 3.5, 4.0f));
        System.out.println("sqrt(16) = " + math.sqrt(16));
        System.out.println("hypot(3, 4) = " + math.hypot(3, 4));
        System.out.println("getpid() = " + libc.getProcessId());
    }
}
