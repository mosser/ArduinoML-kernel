# Build and Deploy ArduinoML with Java on Windows

This guide uses the Java implementation in `embeddeds/java`, the JVM ArduinoML
kernel, and the Arduino IDE. The board is detected on `COM5`.

Run Maven commands from the repository root. Run the generation script from
Git Bash, also at the repository root.

## 1. Install the required dependencies

### Java and Maven

1. Install a JDK. Java 8 or a later JDK is suitable for this Java 8-era project.
   A JDK is required; installing only a JRE is not sufficient.
2. Install Maven 3.
3. Restart VS Code and every open terminal after installing them.
4. Verify the installations:

```powershell
java -version
javac -version
mvn -version
```

If `java` or `javac` is not found, add the JDK `bin` directory to `PATH` and set
`JAVA_HOME` to the JDK installation directory.

### VS Code Java extensions

Install the **Extension Pack for Java** from Microsoft in VS Code. It includes
the Java language server and debugging support. The **Maven for Java** extension
included in the pack is optional but useful for the project explorer.

No Arduino VS Code extension is required for the workflow below.

### Arduino IDE

Install **Arduino IDE 2.x** from the official Arduino website:

- Open **Tools > Board > Boards Manager**
- Install **Arduino AVR Boards**
- Open **Tools > Port** and confirm that `Arduino Uno (COM5)` is available

The board in this guide is an Arduino Uno. If it is not detected, use
**Tools > Get Board Info** after opening the IDE, or close other applications
that may be holding COM5.

## 2. Build the JVM kernel

The Java DSL depends on the kernel's Maven artifact, so install that artifact
into the local Maven repository first:

```powershell
Set-Location kernels/jvm
mvn clean install
Set-Location ../..
```

This creates `kernels/jvm/target/kernel-jvm-1.0.jar` and registers it in the
local Maven repository.

## 3. Generate one or all Arduino sketches

[Main.java](embeddeds/java/src/main/java/Main.java) defines four apps. Run the
root shell script with one scenario digit, or use `--all` to generate all four
sketches sequentially. The script installs the JVM kernel and packages the Java
app using their POM paths, so you do not need to change directories:

```sh
bash generate.sh 1
bash generate.sh --all
```

The script writes sketches to `build/<scenario>/<scenario>.ino`:

| Argument | Scenario | Output |
|---|---|---|
| `1` | Simple alarm | `build/simple_alarm/simple_alarm.ino` |
| `2` | Dual-check alarm | `build/dual_check_alarm/dual_check_alarm.ino` |
| `3` | State-based alarm | `build/state_based_alarm/state_based_alarm.ino` |
| `4` | Multi-state alarm | `build/multi_state_alarm/multi_state_alarm.ino` |

## 5. Deploy to the Arduino Uno

1. Open **Arduino IDE 2.x**.
2. Select **Arduino Uno** under **Tools > Board**.
   On older AVR-based Uno boards, the board entry is also commonly shown as
   **Arduino Uno**.
3. Select `COM5` under **Tools > Port**.
4. Open the generated sketch for the scenario you want to test, for example
   `build/simple_alarm/simple_alarm.ino`.
5. Click **Verify** to compile it.
6. Click **Upload** to flash the Uno.

The Arduino IDE may ask to save or move the sketch into a folder whose name
matches `red_button.ino`. Accept the folder rename/move and continue from the
new sketch location.

## 6. Verify the hardware behavior

The scenarios use active-HIGH buttons with external pull-down resistors. Wire
each button between its input pin and 5V, with a pull-down resistor from the
input pin to GND. The generated inputs use `pinMode(INPUT)`.

- Scenario 1: button on pin 9, LED and resistor on pin 11, active buzzer on
  pin 12.
- Scenario 2: buttons on pins 9 and 10, active buzzer on pin 12.
- Scenario 3: button on pin 9, LED and resistor on pin 12.
- Scenario 4: button on pin 9, LED and resistor on pin 11, active buzzer on
  pin 12.

The level-based scenarios debounce for 200 ms. `isPressed()` scenarios also
detect a debounced press edge.

## Changing the Java example

The four scenario definitions are in [Main.java](embeddeds/java/src/main/java/Main.java).
Edit the relevant app builder, then rerun `bash generate.sh <1|2|3|4>` or
`bash generate.sh --all`.

## Troubleshooting

### COM5 is not available

- Confirm the USB cable supports data, not only charging.
- Reconnect the board and select the newly listed COM port.
- Reinstall or update the Uno USB driver.
- Do not select a COM port already claimed by another serial monitor.

### Maven cannot resolve `kernel-jvm`

Run step 2 again, then rebuild the Java module:

```powershell
Set-Location kernels/jvm
mvn clean install
Set-Location ../../embeddeds/java
mvn clean package
Set-Location ../..
```

### Arduino IDE cannot access COM5

Close the VS Code Java Serial Monitor or any other program using the port, then
reselect COM5 in Arduino IDE and upload again.

### Java compiler or Maven is too old

The project declares Java 1.8 compatibility. A JDK 8 or JDK 11+ installation
should work. Maven 3.6 or newer is recommended.