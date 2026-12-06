package io.github.mosser.arduinoml.embedded.java.dsl;


import io.github.mosser.arduinoml.kernel.behavioral.Condition;
import io.github.mosser.arduinoml.kernel.behavioral.SignalTransition;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;

public class TransitionBuilder {


    private TransitionTableBuilder parent;

    private SignalTransition local;

    TransitionBuilder(TransitionTableBuilder parent, String source) {
        this.parent = parent;
        this.local = new SignalTransition();
        parent.findState(source).addTransition(local);
    }

    public TransitionBuilder when(String sensor) {
        local.addSensor(parent.findSensor(sensor));
        return this;
    }

    public TransitionBuilder and(String sensor) {
        local.addSensor(parent.findSensor(sensor));
        return this;
    }

    public TransitionBuilder simultaneouslyWithin(long milliseconds) {
        local.setCondition(new Condition(milliseconds));
        return this;
    }

    public TransitionBuilder isHigh() {
        local.setValue(SIGNAL.HIGH);
        local.setTriggerMode(SignalTransition.TriggerMode.LEVEL);
        return this;
    }

    public TransitionBuilder isLow() {
        local.setValue(SIGNAL.LOW);
        local.setTriggerMode(SignalTransition.TriggerMode.LEVEL);
        return this;
    }

    public TransitionBuilder isPressed() {
        local.setTriggerMode(SignalTransition.TriggerMode.PRESSED);
        return this;
    }

    public TransitionTableBuilder goTo(String state) {
        local.validate();
        local.setNext(parent.findState(state));
        return parent;
    }


}
