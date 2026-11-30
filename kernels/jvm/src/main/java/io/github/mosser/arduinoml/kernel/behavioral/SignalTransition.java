package io.github.mosser.arduinoml.kernel.behavioral;

import io.github.mosser.arduinoml.kernel.generator.Visitor;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Sensor;

import java.util.ArrayList;
import java.util.List;

public class SignalTransition extends Transition {

    public enum TriggerMode {
        LEVEL,
        PRESSED
    }

    private List<Sensor> sensors = new ArrayList<Sensor>();
    private SIGNAL value;
    private TriggerMode triggerMode = TriggerMode.LEVEL;
    private Condition condition;

    public Sensor getSensor() {
        return sensors.isEmpty() ? null : sensors.get(0);
    }

    public void setSensor(Sensor sensor) {
        sensors.clear();
        if (sensor != null) {
            sensors.add(sensor);
        }
    }

    public List<Sensor> getSensors() {
        return sensors;
    }

    public void setSensors(List<Sensor> sensors) {
        this.sensors = sensors;
    }

    public void addSensor(Sensor sensor) {
        this.sensors.add(sensor);
    }

    public SIGNAL getValue() {
        return value;
    }

    public void setValue(SIGNAL value) {
        this.value = value;
    }

    public TriggerMode getTriggerMode() {
        return triggerMode;
    }

    public void setTriggerMode(TriggerMode triggerMode) {
        this.triggerMode = triggerMode;
    }

    public Condition getCondition() {
        return condition;
    }

    public void setCondition(Condition condition) {
        this.condition = condition;
    }

    public void validate() {
        if (sensors.isEmpty()) {
            throw new IllegalStateException("A signal transition must include at least one sensor");
        }
        if (triggerMode == null) {
            throw new IllegalStateException("A signal transition must define a trigger mode");
        }
        if (triggerMode == TriggerMode.LEVEL && value == null) {
            throw new IllegalStateException("A level transition must define HIGH or LOW");
        }
        if (condition != null) {
            if (sensors.size() < 2) {
                throw new IllegalStateException("A simultaneity condition requires at least two sensors");
            }
            if (triggerMode != TriggerMode.LEVEL || value != SIGNAL.HIGH) {
                throw new IllegalStateException("A simultaneity condition is only valid for a HIGH level transition");
            }
        }
    }

    @Override
    public void accept(Visitor visitor) {
        visitor.visit(this);
    }
}
