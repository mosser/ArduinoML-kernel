# ArduinoML external DSL — BNF

Grammar of the ArduinoML external DSL implemented with ANTLR
(`src/main/antlr4/io/github/mosser/arduinoml/externals/antlr/grammar/Arduinoml.g4`),
written in pure BNF: no `*`, `+` or `?` operators, repetitions and options are
expressed with recursive and empty (`ε`) productions.

## Notation

| Symbol | Meaning |
|---|---|
| `<rule>` | non-terminal |
| `"text"` | terminal (keyword or punctuation) |
| `::=` | definition |
| `\|` | alternative |
| `ε` | empty word |

## Syntactic rules

```bnf
<root>             ::= <declaration> <bricks> <states>

<declaration>      ::= "application" <identifier>

<bricks>           ::= <brick> | <brick> <bricks>
<brick>            ::= <sensor> | <actuator>
<sensor>           ::= "sensor" <location>
<actuator>         ::= "actuator" <location>
<location>         ::= <identifier> ":" <integer>

<states>           ::= <state> | <state> <states>
<state>            ::= <initial-opt> <identifier> "{" <actions> <transitions> "}"
<initial-opt>      ::= "->" | ε

<actions>          ::= ε | <action> <actions>
<action>           ::= <identifier> "<=" <signal>

<transitions>      ::= ε | <transition> <transitions>
<transition>       ::= <sensor-list> <verb> <trigger> <window-opt> "=>" <identifier>
<sensor-list>      ::= <identifier> | <identifier> "and" <sensor-list>
<verb>             ::= "is" | "are"
<trigger>          ::= <signal> | "pressed"
<window-opt>       ::= <window> | ε
<window>           ::= "within" <integer> "ms"
```

## Lexical rules

```bnf
<signal>           ::= "HIGH" | "LOW"

<identifier>       ::= <letter> <identifier-tail>
<identifier-tail>  ::= ε | <identifier-char> <identifier-tail>
<identifier-char>  ::= <letter> | <digit> | "_"

<integer>          ::= <digit> | <digit> <integer>

<letter>           ::= "a" | "b" | ... | "z" | "A" | "B" | ... | "Z"
<digit>            ::= "0" | "1" | "2" | "3" | "4" | "5" | "6" | "7" | "8" | "9"
```

Ignored between tokens:

```bnf
<whitespace>       ::= " " | "\t" | "\n" | "\r"
<comment>          ::= "#" <comment-body>
<comment-body>     ::= ε | <non-eol-char> <comment-body>
<non-eol-char>     ::= any character except "\n" and "\r"
```

Whitespace and comments may appear between any two tokens, and whitespace is
required between two adjacent words (`sensorbutton` is a single identifier).

Keywords (`application`, `sensor`, `actuator`, `is`, `are`, `and`, `pressed`,
`within`, `ms`) and the signals `HIGH` / `LOW` are reserved and cannot be used
as identifiers.

## Example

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

Derivation of the first transition:

```
<transition>
  => <sensor-list> <verb> <trigger> <window-opt> "=>" <identifier>
  => button_1 "and" <sensor-list> <verb> <trigger> <window-opt> "=>" <identifier>
  => button_1 and button_2 are HIGH <window> => buzzing
  => button_1 and button_2 are HIGH within 300 ms => buzzing
```

## Constraints outside the grammar

These rules are checked on the model after parsing, not by the grammar:

- brick names and state names are unique;
- pins are in `2..13` and not shared by two bricks;
- actions target actuators, transitions are triggered by sensors, and target existing states;
- exactly one initial state (`->`);
- a sensor appears at most once in a transition;
- `pressed` is used with a single sensor;
- `within` requires at least two sensors and the `HIGH` signal;
- the `within` duration is between `1` and `2147483647` ms.

`is` and `are` are interchangeable: their agreement with the number of sensors
is not checked (`button_1 and button_2 is HIGH` is accepted).
