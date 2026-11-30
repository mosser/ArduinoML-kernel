package io.github.mosser.arduinoml.kernel.generator;

import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.behavioral.*;
import io.github.mosser.arduinoml.kernel.structural.*;

/**
 * Quick and dirty visitor to support the generation of Wiring code
 */
public class ToWiring extends Visitor<StringBuffer> {
	enum PASS {ONE, TWO}

	private boolean firstTransitionInState;

	public ToWiring() {
		this.result = new StringBuffer();
	}

	private void w(String s) {
		result.append(String.format("%s",s));
	}

	@Override
	public void visit(App app) {
		boolean hasCondition = validateConditions(app);

		//first pass, create global vars
		context.put("pass", PASS.ONE);
		w("// Wiring code generated from an ArduinoML model\n");
		w(String.format("// Application name: %s\n", app.getName())+"\n");

		w("unsigned long debounce = 200;\n");
		w("\nenum STATE {");
		String sep ="";
		for(State state: app.getStates()){
			w(sep);
			state.accept(this);
			sep=", ";
		}
		w("};\n");
		if (app.getInitial() != null) {
			w("STATE currentState = " + app.getInitial().getName()+";\n");
		}

		for(Brick brick: app.getBricks()){
			brick.accept(this);
		}
		if (hasCondition) {
			writeSimultaneityHelper();
		}

		//second pass, setup and loop
		context.put("pass",PASS.TWO);
		w("\nvoid setup(){\n");
		for(Brick brick: app.getBricks()){
			brick.accept(this);
		}
		w("}\n");

		w("\nvoid loop() {\n");
		for(Brick brick: app.getBricks()){
			if (brick instanceof Sensor) {
				writePressDetection((Sensor) brick);
			}
		}
		w("\tswitch(currentState){\n");
		for(State state: app.getStates()){
			state.accept(this);
		}
		w("\t}\n" +
			"}");
	}

	private boolean validateConditions(App app) {
		boolean hasCondition = false;
		for (State state : app.getStates()) {
			for (Transition transition : state.getTransitions()) {
				if (transition instanceof SignalTransition) {
					SignalTransition signalTransition = (SignalTransition) transition;
					signalTransition.validate();
					hasCondition |= signalTransition.getCondition() != null;
				}
			}
		}
		return hasCondition;
	}

	private void writeSimultaneityHelper() {
		w("\nboolean timestampsWithinWindow(unsigned long first, unsigned long second, unsigned long window) {\n");
		w("\tunsigned long now = millis();\n");
		w("\tunsigned long firstAge = now - first;\n");
		w("\tunsigned long secondAge = now - second;\n");
		w("\tif (firstAge > window || secondAge > window) {\n");
		w("\t\treturn false;\n");
		w("\t}\n");
		w("\tunsigned long difference = firstAge > secondAge ? firstAge - secondAge : secondAge - firstAge;\n");
		w("\treturn difference <= window;\n");
		w("}\n");
	}

	@Override
	public void visit(Actuator actuator) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  pinMode(%d, OUTPUT); // %s [Actuator]\n", actuator.getPin(), actuator.getName()));
			return;
		}
	}


	@Override
	public void visit(Sensor sensor) {
		if(context.get("pass") == PASS.ONE) {
			w(String.format("int %sLastReading = LOW;\n", sensor.getName()));
			w(String.format("int %sStableReading = LOW;\n", sensor.getName()));
			w(String.format("unsigned long %sLastChangeTime = 0;\n", sensor.getName()));
			w(String.format("unsigned long %sStableHighTime = 0;\n", sensor.getName()));
			w(String.format("boolean %sPressed = false;\n", sensor.getName()));
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("  pinMode(%d, INPUT);  // %s [Sensor]\n", sensor.getPin(), sensor.getName()));
			return;
		}
	}

	private void writePressDetection(Sensor sensor) {
		String name = sensor.getName();
		w(String.format("\t%sPressed = false;\n", name));
		w(String.format("\tint %sReading = digitalRead(%d);\n", name, sensor.getPin()));
		w(String.format("\tif (%sReading != %sLastReading) {\n", name, name));
		w(String.format("\t\t%sLastReading = %sReading;\n", name, name));
		w(String.format("\t\t%sLastChangeTime = millis();\n", name));
		w("\t}\n");
		w(String.format("\tif (millis() - %sLastChangeTime > debounce && %sStableReading != %sLastReading) {\n",
				name, name, name));
		w(String.format("\t\t%sStableReading = %sLastReading;\n", name, name));
		w(String.format("\t\tif (%sStableReading == HIGH) {\n", name));
		w(String.format("\t\t\t%sStableHighTime = millis();\n", name));
		w("\t\t}\n");
		w(String.format("\t\t%sPressed = %sStableReading == HIGH;\n", name, name));
		w("\t}\n");
	}

	@Override
	public void visit(State state) {
		if(context.get("pass") == PASS.ONE){
			w(state.getName());
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w("\t\tcase " + state.getName() + ":\n");
			for (Action action : state.getActions()) {
				action.accept(this);
			}

			firstTransitionInState = true;
			for (Transition transition : state.getTransitions()) {
				transition.accept(this);
			}
			w("\t\tbreak;\n");
			return;
		}
	}

	@Override
	public void visit(SignalTransition transition) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			String branch = firstTransitionInState ? "if" : "else if";
			firstTransitionInState = false;
			w("\t\t\t" + branch + " (");

			boolean firstSensor = true;
			Condition condition = transition.getCondition();
			for (Sensor sensor : transition.getSensors()) {
				String sensorName = sensor.getName();
				if (!firstSensor) {
					w(" && ");
				}
				if (transition.getTriggerMode() == SignalTransition.TriggerMode.PRESSED) {
					w(sensorName + "Pressed");
				} else {
					w(String.format("%sStableReading == %s", sensorName, transition.getValue()));
				}
				firstSensor = false;
			}
			if (condition != null) {
				for (int first = 0; first < transition.getSensors().size(); first++) {
					for (int second = first + 1; second < transition.getSensors().size(); second++) {
						if (!firstSensor) {
							w(" && ");
						}
						String firstSensorName = transition.getSensors().get(first).getName();
						String secondSensorName = transition.getSensors().get(second).getName();
						w(String.format("timestampsWithinWindow(%sStableHighTime, %sStableHighTime, %dUL)",
								firstSensorName, secondSensorName, condition.getSimultaneityWindowMillis()));
						firstSensor = false;
					}
				}
			}
			w(") {\n");

			w("\t\t\t\tcurrentState = " + transition.getNext().getName() + ";\n");
			w("\t\t\t}\n");
			return;
		}
	}

	@Override
	public void visit(TimeTransition transition) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			int delayInMS = transition.getDelay();
			String branch = firstTransitionInState ? "if" : "else if";
			firstTransitionInState = false;
			w("\t\t\t" + branch + " (true) {\n");
			w(String.format("\t\t\t\tdelay(%d);\n", delayInMS));
			w("\t\t\t\tcurrentState = " + transition.getNext().getName() + ";\n");
			w("\t\t\t}\n");
			return;
		}
	}

	@Override
	public void visit(Action action) {
		if(context.get("pass") == PASS.ONE) {
			return;
		}
		if(context.get("pass") == PASS.TWO) {
			w(String.format("\t\t\tdigitalWrite(%d,%s);\n",action.getActuator().getPin(),action.getValue()));
			return;
		}
	}

}
