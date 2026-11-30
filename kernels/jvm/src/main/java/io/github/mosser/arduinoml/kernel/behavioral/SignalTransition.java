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

    @Override
    public void accept(Visitor visitor) {
        visitor.visit(this);
    }
}
