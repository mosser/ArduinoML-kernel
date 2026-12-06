import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.generator.Visitor;

import static io.github.mosser.arduinoml.embedded.java.dsl.AppBuilder.*;

public class Main {

    public static void main(String[] args) {
        if (args.length != 1) {
            printUsage();
            System.exit(2);
            return;
        }

        App myApp;
        switch (args[0]) {
            case "1":
                myApp = simpleAlarm();
                break;
            case "2":
                myApp = dualCheckAlarm();
                break;
            case "3":
                myApp = stateBasedAlarm();
                break;
            case "4":
                myApp = multiStateAlarm();
                break;
            default:
                System.err.println("Unknown scenario: " + args[0]);
                printUsage();
                System.exit(2);
                return;
        }

        Visitor codeGenerator = new ToWiring();
        myApp.accept(codeGenerator);
        System.out.println(codeGenerator.getResult());
    }

    private static App simpleAlarm() {
        return application("simple_alarm")
                .uses(sensor("button", 9))
                .uses(actuator("led", 11))
                .uses(actuator("buzzer", 12))
                .hasForState("on")
                    .setting("led").toHigh()
                    .setting("buzzer").toHigh()
                .endState()
                .hasForState("off").initial()
                    .setting("led").toLow()
                    .setting("buzzer").toLow()
                .endState()
                .beginTransitionTable()
                    .from("off").when("button").isHigh().goTo("on")
                    .from("on").when("button").isLow().goTo("off")
                .endTransitionTable()
                .build();
    }

    private static App dualCheckAlarm() {
        return application("dual_check_alarm")
                .uses(sensor("button_1", 9))
                .uses(sensor("button_2", 10))
                .uses(actuator("buzzer", 12))
                .hasForState("ready").initial()
                    .setting("buzzer").toLow()
                .endState()
                .hasForState("buzzing")
                    .setting("buzzer").toHigh()
                .endState()
                .hasForState("released")
                    .setting("buzzer").toLow()
                .endState()
                .beginTransitionTable()
                    .from("ready").when("button_1").and("button_2")
                        .simultaneouslyWithin(300).isHigh().goTo("buzzing")
                    .from("buzzing").when("button_1").isLow().goTo("released")
                    .from("buzzing").when("button_2").isLow().goTo("released")
                    .from("released").when("button_1").and("button_2").isLow().goTo("ready")
                .endTransitionTable()
                .build();
    }

    private static App stateBasedAlarm() {
        return application("state_based_alarm")
                .uses(sensor("button", 9))
                .uses(actuator("led", 12))
                .hasForState("on")
                    .setting("led").toHigh()
                .endState()
                .hasForState("off").initial()
                    .setting("led").toLow()
                .endState()
                .beginTransitionTable()
                    .from("off").when("button").isPressed().goTo("on")
                    .from("on").when("button").isPressed().goTo("off")
                .endTransitionTable()
                .build();
    }

    private static App multiStateAlarm() {
        return application("multi_state_alarm")
                .uses(sensor("button", 9))
                .uses(actuator("led", 11))
                .uses(actuator("buzzer", 12))
                .hasForState("ready").initial()
                    .setting("led").toLow()
                    .setting("buzzer").toLow()
                .endState()
                .hasForState("buzzing")
                    .setting("led").toLow()
                    .setting("buzzer").toHigh()
                .endState()
                .hasForState("led_on")
                    .setting("led").toHigh()
                    .setting("buzzer").toLow()
                .endState()
                .beginTransitionTable()
                    .from("ready").when("button").isPressed().goTo("buzzing")
                    .from("buzzing").when("button").isPressed().goTo("led_on")
                    .from("led_on").when("button").isPressed().goTo("ready")
                .endTransitionTable()
                .build();
    }

    private static void printUsage() {
        System.err.println("Usage: java Main <1|2|3|4>");
    }
}
