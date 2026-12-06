# ArduinoML ANTLR4 implementation

  * Author: [Sebastien Mosser](mailto?mosser@i3s.unice.fr)
  * Version: 1.0

This is a quick and dirty implementation of the ArduinoML kernel, using the Java language.

## Organization

  * The `pom.xml` file models the directory as a Maven project. It triggers the ANTLR4 code generation plugin during 
    the build phase to generate the Java code associated to the grammar. It also make possible to run the compiler
    from the command line
  * The `src/main/antlr4` directory contains the grammar (using java convention to implement packages as directories)
  * The `src/main/java` directory contains the compiler code


## Running the example

We consider here that the current directory is the `antlr` directory. 

  1. Make sure the ArduinoML JVM kernel is installed in your local maven repository
    * `cd ../../kernels/jvm; mvn clean install`
  2. Then, compile the ANTLR code (this also runs the tests)
    * `mvn clean package`
  3. Run the compiler using the `exec` plugin, printing the code or writing it to a file:
    * `mvn exec:java -Dexec.args="src/main/resources/red_button.arduinoml"`
    * `mvn exec:java -Dexec.args="src/main/resources/scenarios/simple_alarm.arduinoml out/simple_alarm.ino"`

From the repository root, `bash generate.sh --external --all` generates the four basic scenarios
into `build/external/<scenario>/<scenario>.ino`. They are identical to the sketches produced by the
embedded Java DSL (`bash generate.sh --all`), since both implementations share the JVM kernel and its generator.

## The language

### Concrete syntax (EBNF)

```ebnf
program     ::= "application" IDENTIFIER brick+ state+
brick       ::= ("sensor" | "actuator") IDENTIFIER ":" INTEGER
state       ::= ["->"] IDENTIFIER "{" action* transition* "}"
action      ::= IDENTIFIER "<=" SIGNAL
transition  ::= sensors ("is" | "are") trigger [window] "=>" IDENTIFIER
sensors     ::= IDENTIFIER ("and" IDENTIFIER)*
trigger     ::= SIGNAL | "pressed"
window      ::= "within" INTEGER "ms"

SIGNAL      ::= "HIGH" | "LOW"
IDENTIFIER  ::= LETTER (LETTER | DIGIT | "_")*
INTEGER     ::= DIGIT+
comment     ::= "#" <any character up to the end of the line>
```

### Semantics

  * `->` marks the initial state. A state performs its actions on every loop turn, then evaluates
    its transitions **in declaration order**; the first one that matches is taken.
  * `button is HIGH` / `is LOW` is a *level* condition on the debounced (200 ms) reading of the sensor.
  * `button is pressed` is an *event*: it is true during a single loop turn, when the debounced reading
    goes from `LOW` to `HIGH`. Holding the button does not fire it again.
  * `a and b are HIGH` requires every listed sensor to match. Adding `within 300 ms` also requires the
    debounced rising edges of the sensors to be at most 300 ms old, i.e. a simultaneous push.

### Validation

Syntax errors stop the compiler at the first error. Once parsed, the model is checked and **all**
problems are reported with their line and column:

  * a brick name or a state name declared twice;
  * a pin outside the usable digital pins of an Arduino Uno (2..13, 0 and 1 being used by the serial
    port), or a pin shared by two bricks;
  * an action on an unknown brick or on a sensor, a transition triggered by an unknown brick or by an
    actuator, a sensor listed twice in one transition, a transition towards an unknown state;
  * no initial state, or more than one;
  * `pressed` on several sensors (two presses never land on the same loop turn), `within` on a single
    sensor or on a non-`HIGH` condition.

### Basic scenarios

The four scenarios of the lab are in `src/main/resources/scenarios`, and `ScenariosTest` checks them:

| File | Scenario |
|---|---|
| `simple_alarm.arduinoml` | 1. Very simple alarm |
| `dual_check_alarm.arduinoml` | 2. Dual-check alarm |
| `state_based_alarm.arduinoml` | 3. State-based alarm |
| `multi_state_alarm.arduinoml` | 4. Multi-state alarm |

For example, the dual-check alarm:

```
application dual_check_alarm

sensor   button_1: 9
sensor   button_2: 10
actuator buzzer:   12

-> ready {
    buzzer <= LOW
    button_1 and button_2 are HIGH within 300 ms => buzzing
}

buzzing {
    buzzer <= HIGH
    button_1 is LOW => released
    button_2 is LOW => released
}

released {
    buzzer <= LOW
    button_1 and button_2 are LOW => ready
}
```
    
## Code Description

### The G4 Grammar

The grammar `ArduinoML.g4` defines two elements:

  1. _Lexer_ rules that translates a stream of characters into legible tokens;
  2. _Parser_ rules that translates a stream of tokens into abstract syntax tree nodes.

In addition to these elements, we define at the end of the grammar some helper rules that will skip whitespaces or comments and give name such as `LOWERCASE` to regular expressions used elsewhere in the grammar.


### Implementing a Listener

Based on the grammar, ANTLR build an _Abstract Syntax Tree_ (AST) associated to the grammar. We need to translate this AST into the semantic model associated to the ArduinoML case study (basically, Java classes defined in the `kernel` module).

To perform such a classical task, ANTLR provides a listener-based mechanism. Using this mechanism, you delegate the traversal of the AST and simply register methods that react when entering or exiting nodes of the AST. This is the opposite of a classical visitor, where you control the visiting process. One can ask ANTLR to generate a visitor using a special compilation argument, but for the sake of the example we consider here the usage of the listener approach.

### Executing the compilation process

Running the compiler is quite straightforward (`Main.java`, which delegates to `ArduinomlCompiler`).

First, we obtain a `CharStream` from the file to be used as input by the compiler (method `getCharStream`). Then, we run the compiler on this char stream to obtain an instance of `App` (method `buildModel`), the representation defined by the kernel to model an ArduinoML application. Finally, we trigger a visit of this model to generate the code to be executed on the Arduino board.

### Importing in IntelliJ

For the IntelliJ IDE, do not forget to right-click on the `antlr4` directory inside the `target` one (obtained after running the ANTLR tool on the g4 grammar) ans select _"mark directory as generated source root"_. It will allow IntelliJ to deal with the generated source easily.

