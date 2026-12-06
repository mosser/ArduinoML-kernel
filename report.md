# Report

This report presents the DSLs developed to express the lab's core ArduinoML scenarios and an extension. It describes their models, syntax, and implementation, offering practical experience in designing and using domain-specific languages.

## Team members

 BILANTE Messekpo Jean-Thierry

 BENAQA Saad

## Link to the DSL source code: https://github.com/zarathourstra/ArduinoML-kernel

## Description of the developed language(s)

### Domain model (class diagram)

The original ArduinoML domain model is shown below (also referenced in [`docs/README.md`](./docs/README.md)):

![Original ArduinoML domain model](./kernels/uml/ArduinoML.png)

The figure presents the baseline model and its simplified cardinalities. The JVM model extends it as follows:

- **Multiple transitions per state** (`State` to `0..* Transition`): supports alternative outgoing transitions, such as either button release leaving `BUZZING`, and enables a timed transition alongside other transitions.
- **Multiple sensors per signal transition** (`SignalTransition` to `1..* Sensor`): lets one transition require several sensors to have the same signal value; together they form an AND condition.
- **Optional temporal `Condition` on a `SignalTransition`**: stores a simultaneity window so a multi-sensor transition can require rising edges to occur within a specified interval.
- **`TimeTransition` as a subclass of `Transition`, with a delay in milliseconds**: represents an outgoing transition activated after its source state has been active for the configured duration. For the LED scenario, the transition from `LIT` back to `WAITING` after 800 ms ends the period in which the `HIGH` action is effective; the target state's `LOW` action turns the LED off.

The last two timing concepts are distinct: `Condition` limits the time between sensor events, while `TimeTransition` schedules a transition after time spent in a state. The extended domain model is shown below:

![Extended ArduinoML domain model](./image.png)

### Concrete syntax (BNF-like notation)

#### External eBNF

The external DSL is defined by the ANTLR grammar. Its essential syntax is:

```ebnf
program          ::= declaration, bricks, states, EOF ;
declaration      ::= "application", identifier ;

bricks           ::= ( sensor | actuator ), { sensor | actuator } ;
sensor           ::= "sensor", location ;
actuator         ::= "actuator", location ;
location         ::= identifier, ":", integer ;

states           ::= state, { state } ;
state            ::= [ initial ], identifier, "{",
                   { action }, { transition }, "}" ;
initial          ::= "->" ;
action           ::= identifier, "<=", signal ;

transition       ::= sensor-list, ( "is" | "are" ), trigger,
                   [ window ], "=>", identifier ;
sensor-list      ::= identifier, { "and", identifier } ;
trigger          ::= signal | "pressed" ;
window           ::= "within", integer, "ms" ;

signal           ::= "HIGH" | "LOW" ;
identifier       ::= letter, { letter | digit | "_" } ;
integer          ::= digit, { digit } ;
letter           ::= [A-Z] | [a-z] ;
digit            ::= [0-9] ;
```

The optional `window` constrains the simultaneity of sensor events; it is not a delayed transition. Model validation restricts it to a multi-sensor `HIGH` transition. This external grammar has no `after` form for a `TimeTransition`.

#### Embedded eBNF
The embedded DSL is a fluent Java API rather than a standalone grammar. The EBNF below abstracts the builder-call sequence; quoted method names are API calls used like keywords, not Java reserved words. The surrounding Java declaration or `return` statement is omitted.

```ebnf
app-expression      ::= "application(", string, ")",
                      { brick-use },
                      state-declaration, { state-declaration },
                      ".beginTransitionTable()",
                      { transition-declaration },
                      ".endTransitionTable()",
                      ".build()" ;

brick-use           ::= ".uses(", brick-factory, ")" ;
brick-factory       ::= "sensor(", string, ",", integer, ")"
                    | "actuator(", string, ",", integer, ")" ;

state-declaration   ::= ".hasForState(", string, ")",
                      [ ".initial()" ],
                      { action-declaration },
                      ".endState()" ;
action-declaration  ::= ".setting(", string, ")",
                      ( ".toHigh()" | ".toLow()" ) ;

transition-declaration
                    ::= signal-transition | timed-transition ;
signal-transition  ::= ".from(", string, ")",
                      ".when(", string, ")",
                      { ".and(", string, ")" },
                      [ ".simultaneouslyWithin(", integer, ")" ],
                      trigger,
                      ".goTo(", string, ")" ;
timed-transition   ::= ".from(", string, ")",
                      ".after(", integer, ")",
                      ".goTo(", string, ")" ;
trigger             ::= ".isHigh()" | ".isLow()" | ".isPressed()" ;

string              ::= Java-string-literal ;
integer             ::= decimal-integer ;
```

In this API, `.and(...)` adds sensors to the same transition condition, while another `.from(...)` declares an alternative outgoing transition. `.simultaneouslyWithin(...)` is valid only for a multi-sensor `HIGH` transition. The timed form `.from("lit").after(800).goTo("waiting")` creates a `TimeTransition` from `lit` to `waiting`; the argument to `.after(...)` is a delay measured in milliseconds, starting when the source state is entered.

### Extension and its implementation

The extension prompt asks for a push on `B1` to switch `LED1` on and for the light to switch off 800 ms later, after which the system must wait for another push. In terms of the model above, the expected sequence is: `WAITING` receives a `PRESSED` transition to `LIT`, whose action sets `LED1` to `HIGH`; after 800 ms, a transition from `LIT` returns to `WAITING`, whose action sets the LED to `LOW`.

This led us to distinguish an action's output value from the event that ends its effect. `Action` describes the actuator value while its state is active; it does not determine when that state ends. The 800 ms therefore belongs to the transition leaving `LIT`, rather than to the `HIGH` action or the button transition entering `LIT`. This keeps the extension aligned with the state/transition structure of the domain model and makes the timed exit explicit.

The timer is scoped to its source state. If another outgoing transition fires first and leaves that state, the pending timed transition is no longer eligible and must be canceled; it must not fire later from a state the machine has already left.

We represent the timed exit with `TimeTransition`, a subclass of `Transition` carrying a delay in milliseconds and the usual target state. A state can own this timed transition alongside other outgoing transitions. The kernel's visitor emits the delay and then assigns the target to `currentState`; the target state's action then applies `LOW` to the LED. In the generated code, the timeout uses Arduino's blocking `delay()`. This realizes the sequential 800 ms behavior, but pauses sensor evaluation during the wait. When multiple transitions leave the same state, declaration order also matters: an earlier matching signal transition can leave before the timeout branch is reached, while a timeout placed first blocks evaluation and takes precedence.

## Scenarios implemented using the language(s)

The project implements the four basic scenarios described in the lab document—simple alarm, dual-check alarm, state-based alarm, and multi-state alarm—along with the temporal-transition extension. In the embedded Java DSL, each scenario is built as a single `App` object and passed to the generator. In the external ANTLR DSL, each basic scenario is defined in its own `.arduinoml` file. The temporal extension is represented in the JVM model and code-generation path by `TimeTransition`.

From the repository root, generate all five scenarios for the embedded Java DSL with:

```sh
bash generate.sh --all
```

Generate the same scenarios using the external ANTLR DSL with:

```sh
bash generate.sh --external --all
```

## Critical analysis

### DSL implementation with respect to the ArduinoML use case

The DSLs fit ArduinoML's core use case well: the model has direct concepts for sensors, actuators, states, actions, and transitions, and both the fluent Java API and external syntax can express the lab's basic state-machine scenarios. The shared model also allows these different front ends to use the same code-generation path. Multiple outgoing transitions and combined sensor conditions make the examples more expressive than a one-transition-per-state model.

There are, however, limits to the current language. Combined sensor conditions are restricted, and alternative transitions are evaluated in declaration order, so the model's behavior can depend on how transitions are listed. The time-transition model and generation path express the sequential LED-pulse scenario, but the generated blocking `delay()` pauses sensor evaluation during the interval and limits responsiveness when other events may occur.

We also found that even small changes to the model often required substantial corresponding changes in code generation, as well as keeping the DSL builders and parser consistent with the model. This coupling is a significant development and maintenance cost. Starting with a broader, more extensible metamodel might reduce repeated structural changes, though it risks adding complexity for concepts the use case may never need. More generally, maintaining a DSL and its generation layer can become a bottleneck when the team is small or the language serves only a few simple scenarios. The investment is more worthwhile when the shared model is important—for example, when multiple front ends, reusable models, or consistent generation justify the extra layer. Overall, the DSL is a practical fit for the lab's core examples, but its benefits should be weighed against the cost of evolving and maintaining the model-to-code pipeline.

### Technology chosen to implement the DSL(s)

We chose Java for the embedded DSL because it was familiar to the team and integrates directly with the model and code generator. Its fluent API lets a model be written as a sequence of domain-like calls; although it remains Java code, we found the chained expressions reasonably readable.

For the external DSL, we chose ANTLR because its grammar generates a parser that integrates with the Java implementation. The user-facing syntax is defined by the grammar—not by ANTLR itself—and, in our assessment, reads clearly enough to be approachable even to non-programmers.

Together, these choices offer complementary ways to express the same models: a Java-based fluent API for team members comfortable with programming, and a concise textual syntax for those who prefer a more domain-oriented notation. We consider this combination well suited to a transversal-skills team, while sharing the same underlying model and Java code-generation path.

## Responsibilities of each team member

| Project element | BILANTE Messekpo Jean-Thierry | BENAQA Saad |
|---|---|---|
| Embedded Java DSL scenarios | Four basic scenarios | Temporal extension |
| External ANTLR DSL scenarios | Temporal extension | Four basic scenarios |
| BNF specification | Embedded DSL | External DSL |
| Model validation | Joint contribution | Joint contribution |
| Domain-model diagram | Conceptualized jointly | Conceptualized jointly |
| Report | Contributed jointly | Contributed jointly |