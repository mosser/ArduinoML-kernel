import io.github.mosser.arduinoml.externals.antlr.ArduinomlCompiler;
import io.github.mosser.arduinoml.externals.antlr.ModelValidationException;
import org.antlr.v4.runtime.misc.ParseCancellationException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Command line entry point: {@code Main <input.arduinoml> [output.ino]}.
 * The generated code is printed on stdout, or written to the output file when one is given.
 * Diagnostics always go to stderr, so that stdout can be redirected to a sketch.
 */
public class Main {

    private static final int INVALID_PROGRAM = 1;
    private static final int USAGE_ERROR = 2;

    public static void main(String[] args) throws IOException {
        if (args.length < 1 || args.length > 2) {
            System.err.println("Usage: java Main <input.arduinoml> [output.ino]");
            System.exit(USAGE_ERROR);
            return;
        }

        Path input = Paths.get(args[0]);
        String code;
        try {
            code = ArduinomlCompiler.compile(input);
        } catch (NoSuchFileException e) {
            System.err.println(input + ": no such file");
            System.exit(USAGE_ERROR);
            return;
        } catch (ParseCancellationException e) {
            System.err.println(input + ": syntax error, " + e.getMessage());
            System.exit(INVALID_PROGRAM);
            return;
        } catch (ModelValidationException e) {
            System.err.println(input + ": " + e.getMessage());
            System.exit(INVALID_PROGRAM);
            return;
        }

        if (args.length == 2) {
            Path output = Paths.get(args[1]);
            if (output.getParent() != null) {
                Files.createDirectories(output.getParent());
            }
            Files.writeString(output, code + "\n");
            System.err.println("Generated " + output);
        } else {
            System.out.println(code);
        }
    }

}
