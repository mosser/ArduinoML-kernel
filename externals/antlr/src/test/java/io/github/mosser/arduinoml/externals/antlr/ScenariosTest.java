package io.github.mosser.arduinoml.externals.antlr;

import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.SignalTransition;
import io.github.mosser.arduinoml.kernel.behavioral.State;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.misc.ParseCancellationException;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ScenariosTest {

    /* ---------------- The four basic scenarios ---------------- */

    @Test
    public void simpleAlarmUsesLevelTransitions() throws IOException {
        App app = model("simple_alarm");
        assertEquals("off", app.getInitial().getName());
        assertEquals(3, app.getBricks().size());

        String code = compile("simple_alarm");
        assertTrue(code.contains("if (buttonStableReading == HIGH) {\n\t\t\t\tcurrentState = on;"));
        assertTrue(code.contains("if (buttonStableReading == LOW) {\n\t\t\t\tcurrentState = off;"));
        assertTrue(code.contains("digitalWrite(11,HIGH);"));
        assertTrue(code.contains("digitalWrite(12,HIGH);"));
    }

    @Test
    public void dualCheckAlarmCombinesSensorsWithinAWindow() throws IOException {
        App app = model("dual_check_alarm");
        State buzzing = state(app, "buzzing");
        assertEquals(2, buzzing.getTransitions().size());

        SignalTransition arm = (SignalTransition) state(app, "ready").getTransition();
        assertEquals(2, arm.getSensors().size());
        assertNotNull(arm.getCondition());
        assertEquals(300, arm.getCondition().getSimultaneityWindowMillis());

        String code = compile("dual_check_alarm");
        assertTrue(code.contains("if (button_1StableReading == HIGH && button_2StableReading == HIGH && "
                + "timestampsWithinWindow(button_1StableHighTime, button_2StableHighTime, 300UL)) {"));
        assertTrue(code.contains("if (button_1StableReading == LOW) {\n\t\t\t\tcurrentState = released;\n\t\t\t}\n"
                + "\t\t\telse if (button_2StableReading == LOW) {\n\t\t\t\tcurrentState = released;"));
        assertTrue(code.contains("if (button_1StableReading == LOW && button_2StableReading == LOW) {"));
    }

    @Test
    public void stateBasedAlarmTogglesOnPress() throws IOException {
        String code = compile("state_based_alarm");
        assertTrue(code.contains("if (buttonPressed) {\n\t\t\t\tcurrentState = on;"));
        assertTrue(code.contains("if (buttonPressed) {\n\t\t\t\tcurrentState = off;"));
        assertTrue(code.indexOf("buttonPressed = false;") < code.indexOf("switch(currentState)"));
    }

    @Test
    public void multiStateAlarmCyclesThroughThreeStates() throws IOException {
        App app = model("multi_state_alarm");
        assertEquals(3, app.getStates().size());
        assertEquals("buzzing", state(app, "ready").getTransition().getNext().getName());
        assertEquals("led_on", state(app, "buzzing").getTransition().getNext().getName());
        assertEquals("ready", state(app, "led_on").getTransition().getNext().getName());

        String code = compile("multi_state_alarm");
        assertTrue(code.contains("enum STATE {ready, buzzing, led_on};"));
        assertTrue(code.contains("STATE currentState = ready;"));
    }

    /* ---------------- Syntax and validation errors ---------------- */

    @Test(expected = ParseCancellationException.class)
    public void misspelledKeywordIsASyntaxError() {
        ArduinomlCompiler.compile("application a sensore b: 9 -> s { }");
    }

    @Test
    public void reportsAllValidationErrorsWithLocations() {
        String program = String.join("\n",
                "application broken",
                "sensor button: 9",
                "sensor other: 9",           // pin already used
                "actuator led: 14",          // not a digital pin
                "actuator buzzer: 12",
                "-> idle {",
                "  button <= HIGH",          // a sensor is not assignable
                "  buzzer is HIGH => idle",  // an actuator cannot trigger
                "  button is LOW => nowhere",// unknown state
                "}",
                "-> again { }");             // second initial state
        try {
            ArduinomlCompiler.compile(program);
            fail("the model should be rejected");
        } catch (ModelValidationException e) {
            String errors = String.join("\n", e.getErrors());
            assertTrue(errors, errors.contains("line 3:14 pin 9 is already used by 'button'"));
            assertTrue(errors, errors.contains("line 4:14 pin 14 is not a usable digital pin"));
            assertTrue(errors, errors.contains("line 7:2 'button' is a sensor and cannot be assigned"));
            assertTrue(errors, errors.contains("line 8:2 'buzzer' is an actuator and cannot trigger a transition"));
            assertTrue(errors, errors.contains("unknown state 'nowhere'"));
            assertTrue(errors, errors.contains("line 11:0 only one initial state is allowed"));
        }
    }

    @Test
    public void oversizedNumbersAreReportedInsteadOfCrashing() {
        assertRejected("application a sensor b: 99999999999 -> s { }", "pin 99999999999 is not a usable digital pin");
        assertRejected("application a sensor b: 9 sensor c: 10 -> s { b and c are HIGH within 99999999999 ms => s }",
                "the simultaneity window must be between 1 and");
    }

    @Test
    public void requiresAnInitialState() {
        assertRejected("application a sensor b: 9 s { }", "must declare an initial state");
    }

    @Test
    public void windowNeedsSeveralSensorsAndHighLevel() {
        assertRejected("application a sensor b: 9 -> s { b is HIGH within 300 ms => s }",
                "'within' requires at least two sensors");
        assertRejected("application a sensor b: 9 sensor c: 10 -> s { b and c are LOW within 300 ms => s }",
                "'within' only applies to a HIGH level transition");
    }

    @Test
    public void pressedOnlyAppliesToOneSensor() {
        assertRejected("application a sensor b: 9 sensor c: 10 -> s { b and c are pressed => s }",
                "'pressed' only applies to a single sensor");
    }

    /* ---------------- Helpers ---------------- */

    private static App model(String scenario) throws IOException {
        String resource = "/scenarios/" + scenario + ".arduinoml";
        try (InputStream program = ScenariosTest.class.getResourceAsStream(resource)) {
            assertNotNull("missing scenario " + resource, program);
            return ArduinomlCompiler.buildModel(CharStreams.fromStream(program));
        }
    }

    private static String compile(String scenario) throws IOException {
        return ArduinomlCompiler.generate(model(scenario));
    }

    private static State state(App app, String name) {
        return app.getStates().stream()
                .filter(s -> s.getName().equals(name))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no state " + name));
    }

    private static void assertRejected(String program, String expectedMessage) {
        try {
            ArduinomlCompiler.compile(program);
            fail("the model should be rejected");
        } catch (ModelValidationException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(expectedMessage));
        }
    }
}
