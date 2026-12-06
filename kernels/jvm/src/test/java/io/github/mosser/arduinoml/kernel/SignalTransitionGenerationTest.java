package io.github.mosser.arduinoml.kernel;

import io.github.mosser.arduinoml.kernel.behavioral.Condition;
import io.github.mosser.arduinoml.kernel.behavioral.SignalTransition;
import io.github.mosser.arduinoml.kernel.behavioral.State;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Sensor;
import java.util.Arrays;
import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class SignalTransitionGenerationTest {

    @Test
    public void pressedTransitionGeneratesDebouncedOneShotEvent() {
        String wiring = generate(SignalTransition.TriggerMode.PRESSED);

        assertTrue(wiring.contains("buttonPressed = false;"));
        assertTrue(wiring.contains("buttonPressed = buttonStableReading == HIGH;"));
        assertTrue(wiring.contains("if (buttonPressed) {"));
        assertTrue(wiring.indexOf("buttonPressed = false;") < wiring.indexOf("switch(currentState)"));
    }

    @Test
    public void levelTransitionUsesDebouncedStableReading() {
        String wiring = generate(SignalTransition.TriggerMode.LEVEL);

        assertTrue(wiring.contains("if (buttonStableReading == HIGH) {"));
    }

    @Test
    public void simultaneousSensorsGenerateWindowChecksAndAlternativeBranches() {
        App app = new App();
        app.setName("two_buttons");

        Sensor firstButton = sensor("button_1", 9);
        Sensor secondButton = sensor("button_2", 10);
        app.getBricks().add(firstButton);
        app.getBricks().add(secondButton);

        State off = new State();
        off.setName("off");
        State on = new State();
        on.setName("on");
        app.getStates().add(off);
        app.getStates().add(on);
        app.setInitial(off);

        SignalTransition bothPressed = new SignalTransition();
        bothPressed.setNext(on);
        bothPressed.setValue(SIGNAL.HIGH);
        bothPressed.setSensors(Arrays.asList(firstButton, secondButton));
        bothPressed.setCondition(new Condition(300));
        off.addTransition(bothPressed);

        SignalTransition firstPress = transition(firstButton, off, SignalTransition.TriggerMode.LEVEL);
        firstPress.setValue(SIGNAL.LOW);
        on.addTransition(firstPress);

        SignalTransition secondPress = transition(secondButton, off, SignalTransition.TriggerMode.LEVEL);
        secondPress.setValue(SIGNAL.LOW);
        on.addTransition(secondPress);

        ToWiring generator = new ToWiring();
        app.accept(generator);
        String wiring = generator.getResult().toString();

        assertTrue(wiring.contains("button_1StableReading == HIGH && button_2StableReading == HIGH && " +
                "timestampsWithinWindow(button_1StableHighTime, button_2StableHighTime, 300UL)"));
        assertTrue(wiring.contains("button_1StableHighTime = millis();"));
        assertTrue(wiring.contains("boolean timestampsWithinWindow(unsigned long first, unsigned long second, unsigned long window)"));
        assertTrue(wiring.contains("if (firstAge > window || secondAge > window) {"));
        assertTrue(wiring.contains("if (button_1StableReading == LOW) {"));
        assertTrue(wiring.contains("currentState = off;\n" +
                "\t\t\t}\n" +
                "\t\t\telse if (button_2StableReading == LOW) {"));
    }

    @Test(expected = IllegalStateException.class)
    public void simultaneityWindowRequiresMultipleSensors() {
        SignalTransition transition = new SignalTransition();
        transition.setSensor(sensor("button", 9));
        transition.setValue(SIGNAL.HIGH);
        Condition condition = new Condition(300);
        transition.setCondition(condition);

        condition.validateCondition(transition);
    }

    @Test(expected = IllegalStateException.class)
    public void simultaneityConditionOnlyAppliesToHighLevelTransitions() {
        SignalTransition transition = new SignalTransition();
        transition.setSensors(Arrays.asList(sensor("button_1", 9), sensor("button_2", 10)));
        transition.setValue(SIGNAL.LOW);

        new Condition(300).validateCondition(transition);
    }

    private String generate(SignalTransition.TriggerMode triggerMode) {
        App app = new App();
        app.setName("toggle");

        Sensor button = new Sensor();
        button.setName("button");
        button.setPin(9);
        app.getBricks().add(button);

        State off = new State();
        off.setName("off");
        State on = new State();
        on.setName("on");
        app.getStates().add(off);
        app.getStates().add(on);
        app.setInitial(off);

        SignalTransition offToOn = transition(button, on, triggerMode);
        SignalTransition onToOff = transition(button, off, triggerMode);
        off.addTransition(offToOn);
        on.addTransition(onToOff);

        ToWiring generator = new ToWiring();
        app.accept(generator);
        return generator.getResult().toString();
    }

    private SignalTransition transition(Sensor sensor, State next, SignalTransition.TriggerMode triggerMode) {
        SignalTransition transition = new SignalTransition();
        transition.addSensor(sensor);
        transition.setValue(SIGNAL.HIGH);
        transition.setTriggerMode(triggerMode);
        transition.setNext(next);
        return transition;
    }

    private Sensor sensor(String name, int pin) {
        Sensor sensor = new Sensor();
        sensor.setName(name);
        sensor.setPin(pin);
        return sensor;
    }
}
