package io.github.mosser.arduinoml.externals.antlr;

import io.github.mosser.arduinoml.externals.antlr.grammar.ArduinomlBaseListener;
import io.github.mosser.arduinoml.externals.antlr.grammar.ArduinomlParser;
import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.Action;
import io.github.mosser.arduinoml.kernel.behavioral.Condition;
import io.github.mosser.arduinoml.kernel.behavioral.SignalTransition;
import io.github.mosser.arduinoml.kernel.behavioral.State;
import io.github.mosser.arduinoml.kernel.structural.Actuator;
import io.github.mosser.arduinoml.kernel.structural.Brick;
import io.github.mosser.arduinoml.kernel.structural.SIGNAL;
import io.github.mosser.arduinoml.kernel.structural.Sensor;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.TerminalNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds a kernel {@link App} from the parse tree and checks that it can be realised on an Arduino Uno.
 * Every semantic error is collected with its location, so that the user gets all of them at once.
 */
public class ModelBuilder extends ArduinomlBaseListener {

    /** Digital pins usable on an Arduino Uno (0 and 1 are reserved for the serial port). */
    static final int MIN_PIN = 2;
    static final int MAX_PIN = 13;

    /********************
     ** Business Logic **
     ********************/

    private App theApp = null;
    private boolean built = false;
    private final List<String> errors = new ArrayList<>();

    /**
     * @return the model built during the last walk
     * @throws ModelValidationException if the program is not a valid ArduinoML model
     */
    public App retrieve() {
        if (!built) {
            throw new IllegalStateException("Cannot retrieve a model that was not created!");
        }
        if (!errors.isEmpty()) {
            throw new ModelValidationException(errors);
        }
        return theApp;
    }

    /*******************
     ** Symbol tables **
     *******************/

    private final Map<String, Sensor>   sensors   = new HashMap<>();
    private final Map<String, Actuator> actuators = new HashMap<>();
    private final Map<Integer, Brick>   pins      = new HashMap<>();
    private final Map<String, State>    states    = new HashMap<>();
    private final List<Binding>         bindings  = new ArrayList<>();

    /** A transition whose target state may not have been declared yet when the transition is read. */
    private static class Binding {
        final State from;
        final Token to;
        final SignalTransition transition;

        Binding(State from, Token to, SignalTransition transition) {
            this.from = from;
            this.to = to;
            this.transition = transition;
        }
    }

    private State currentState = null;

    /**************************
     ** Listening mechanisms **
     **************************/

    @Override
    public void enterRoot(ArduinomlParser.RootContext ctx) {
        built = false;
        theApp = new App();
        errors.clear();
        sensors.clear();
        actuators.clear();
        pins.clear();
        states.clear();
        bindings.clear();
    }

    @Override
    public void exitRoot(ArduinomlParser.RootContext ctx) {
        // Resolving target states, keeping the declaration order of the transitions
        for (Binding binding : bindings) {
            State next = states.get(binding.to.getText());
            if (next == null) {
                error(binding.to, "unknown state '" + binding.to.getText() + "'");
                continue;
            }
            binding.transition.setNext(next);
            binding.from.addTransition(binding.transition);
        }
        if (theApp.getInitial() == null) {
            errors.add("the application must declare an initial state (prefix it with '->')");
        }
        this.built = true;
    }

    @Override
    public void enterDeclaration(ArduinomlParser.DeclarationContext ctx) {
        theApp.setName(ctx.name.getText());
    }

    @Override
    public void enterSensor(ArduinomlParser.SensorContext ctx) {
        Sensor sensor = new Sensor();
        if (declareBrick(sensor, ctx.location())) {
            sensors.put(sensor.getName(), sensor);
        }
    }

    @Override
    public void enterActuator(ArduinomlParser.ActuatorContext ctx) {
        Actuator actuator = new Actuator();
        if (declareBrick(actuator, ctx.location())) {
            actuators.put(actuator.getName(), actuator);
        }
    }

    /**
     * Adds the brick to the application and checks its pin.
     *
     * @return false if the name is already taken. A brick with an invalid pin is still registered,
     * so that the statements referencing it do not produce cascading "unknown brick" errors.
     */
    private boolean declareBrick(Brick brick, ArduinomlParser.LocationContext location) {
        String name = location.id.getText();
        if (sensors.containsKey(name) || actuators.containsKey(name)) {
            error(location.id, "brick '" + name + "' is already declared");
            return false;
        }
        brick.setName(name);

        Integer pin = parseInteger(location.port);
        if (pin == null || pin < MIN_PIN || pin > MAX_PIN) {
            error(location.port, "pin " + location.port.getText()
                    + " is not a usable digital pin (expected " + MIN_PIN + ".." + MAX_PIN + ")");
        } else if (pins.containsKey(pin)) {
            error(location.port, "pin " + pin + " is already used by '" + pins.get(pin).getName() + "'");
        } else {
            brick.setPin(pin);
            pins.put(pin, brick);
        }
        theApp.getBricks().add(brick);
        return true;
    }

    @Override
    public void enterState(ArduinomlParser.StateContext ctx) {
        State local = new State();
        local.setName(ctx.name.getText());
        if (states.containsKey(local.getName())) {
            error(ctx.name, "state '" + local.getName() + "' is already declared");
        }
        this.currentState = local;
        this.states.put(local.getName(), local);
    }

    @Override
    public void exitState(ArduinomlParser.StateContext ctx) {
        this.theApp.getStates().add(this.currentState);
        this.currentState = null;
    }

    @Override
    public void enterAction(ArduinomlParser.ActionContext ctx) {
        String receiver = ctx.receiver.getText();
        Actuator actuator = actuators.get(receiver);
        if (actuator == null) {
            error(ctx.receiver, sensors.containsKey(receiver)
                    ? "'" + receiver + "' is a sensor and cannot be assigned"
                    : "unknown actuator '" + receiver + "'");
            return;
        }
        Action action = new Action();
        action.setActuator(actuator);
        action.setValue(SIGNAL.valueOf(ctx.value.getText()));
        currentState.getActions().add(action);
    }

    @Override
    public void enterTransition(ArduinomlParser.TransitionContext ctx) {
        SignalTransition transition = new SignalTransition();
        List<TerminalNode> sensorNames = ctx.sensorList().IDENTIFIER();
        addSensors(transition, sensorNames);

        if (ctx.trigger().pressed != null) {
            transition.setTriggerMode(SignalTransition.TriggerMode.PRESSED);
            if (sensorNames.size() > 1) {
                error(ctx.trigger().pressed,
                        "'pressed' only applies to a single sensor (two presses never happen in the same loop turn)");
            }
        } else {
            transition.setTriggerMode(SignalTransition.TriggerMode.LEVEL);
            transition.setValue(SIGNAL.valueOf(ctx.trigger().level.getText()));
        }

        if (ctx.window() != null) {
            addSimultaneityWindow(transition, sensorNames.size(), ctx.window().duration);
        }

        bindings.add(new Binding(currentState, ctx.next, transition));
    }

    private void addSensors(SignalTransition transition, List<TerminalNode> sensorNames) {
        Set<String> seen = new HashSet<>();
        for (TerminalNode node : sensorNames) {
            String name = node.getText();
            Sensor sensor = sensors.get(name);
            if (sensor == null) {
                error(node.getSymbol(), actuators.containsKey(name)
                        ? "'" + name + "' is an actuator and cannot trigger a transition"
                        : "unknown sensor '" + name + "'");
            } else if (!seen.add(name)) {
                error(node.getSymbol(), "sensor '" + name + "' is listed twice in the same transition");
            } else {
                transition.addSensor(sensor);
            }
        }
    }

    private void addSimultaneityWindow(SignalTransition transition, int sensorCount, Token duration) {
        Integer millis = parseInteger(duration);
        if (millis == null || millis == 0) {
            error(duration, "the simultaneity window must be between 1 and " + Integer.MAX_VALUE + " ms");
        } else {
            transition.setCondition(new Condition(millis));
        }
        if (sensorCount < 2) {
            error(duration, "'within' requires at least two sensors");
        }
        if (transition.getValue() != SIGNAL.HIGH) {
            error(duration, "'within' only applies to a HIGH level transition");
        }
    }

    @Override
    public void enterInitial(ArduinomlParser.InitialContext ctx) {
        if (theApp.getInitial() != null) {
            error(ctx.getStart(), "only one initial state is allowed ('"
                    + theApp.getInitial().getName() + "' is already initial)");
            return;
        }
        this.theApp.setInitial(this.currentState);
    }

    /*************
     ** Helpers **
     *************/

    /** @return the value of an INTEGER token, or null if it does not fit in an int */
    private static Integer parseInteger(Token token) {
        try {
            return Integer.parseInt(token.getText());
        } catch (NumberFormatException tooLarge) {
            return null;
        }
    }

    private void error(Token token, String message) {
        errors.add("line " + token.getLine() + ":" + token.getCharPositionInLine() + " " + message);
    }

}
