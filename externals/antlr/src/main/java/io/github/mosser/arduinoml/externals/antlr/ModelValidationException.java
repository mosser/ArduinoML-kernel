package io.github.mosser.arduinoml.externals.antlr;

import java.util.List;

/** Raised when a syntactically valid program cannot be realised on the Arduino platform. */
public class ModelValidationException extends RuntimeException {

    private final List<String> errors;

    public ModelValidationException(List<String> errors) {
        super("Invalid ArduinoML model:\n  " + String.join("\n  ", errors));
        this.errors = List.copyOf(errors);
    }

    /** @return the errors, each one prefixed by its location ("line L:C") when it has one */
    public List<String> getErrors() {
        return errors;
    }
}
