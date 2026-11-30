package io.github.mosser.arduinoml.kernel.behavioral;

public class Condition {

    private final long simultaneityWindowMillis;

    public Condition(long simultaneityWindowMillis) {
        if (simultaneityWindowMillis <= 0 || simultaneityWindowMillis > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Simultaneity window must be between 1 and 2147483647 milliseconds");
        }
        this.simultaneityWindowMillis = simultaneityWindowMillis;
    }

    public long getSimultaneityWindowMillis() {
        return simultaneityWindowMillis;
    }
}
