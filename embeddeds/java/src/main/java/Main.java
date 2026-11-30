import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.generator.Visitor;

import static io.github.mosser.arduinoml.embedded.java.dsl.AppBuilder.*;

public class Main {


    public static void main (String[] args) {

        App myApp =
                application("red_button")
                        .uses(sensor("button_1", 9))
                        .uses(sensor("button_2", 10))
                        .uses(actuator("buzzer", 12))
                        .hasForState("on")
                            .setting("buzzer").toHigh()
                        .endState()
                        .hasForState("off").initial()
                            .setting("buzzer").toLow()
                        .endState()
                        .beginTransitionTable()
                            .from("off").when("button_1").and("button_2").isHigh().goTo("on")
                            .from("on").when("button_1").isLow().goTo("off")
                            .from("on").when("button_2").isLow().goTo("off")
                        .endTransitionTable()
                .build();


        Visitor codeGenerator = new ToWiring();
        myApp.accept(codeGenerator);
        System.out.println(codeGenerator.getResult());
    }

}
