package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.structural.SIGNAL;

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

    public void validateCondition(SignalTransition transition) {
        if (transition.getSensors().size() < 2) {
            throw new IllegalStateException("A simultaneity condition requires at least two sensors");
        }
        if (transition.getTriggerMode() != SignalTransition.TriggerMode.LEVEL
                || transition.getValue() != SIGNAL.HIGH) {
            throw new IllegalStateException("A simultaneity condition is only valid for a HIGH level transition");
        }
    }
}
