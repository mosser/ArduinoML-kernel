package io.github.mosser.arduinoml.externals.antlr;

import io.github.mosser.arduinoml.externals.antlr.grammar.ArduinomlLexer;
import io.github.mosser.arduinoml.externals.antlr.grammar.ArduinomlParser;
import io.github.mosser.arduinoml.kernel.App;
import io.github.mosser.arduinoml.kernel.generator.ToWiring;
import io.github.mosser.arduinoml.kernel.generator.Visitor;
import org.antlr.v4.runtime.CharStream;
import org.antlr.v4.runtime.CharStreams;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.tree.ParseTreeWalker;

import java.io.IOException;
import java.nio.file.Path;

/** Text program -> ArduinoML model (kernel) -> Arduino code. */
public final class ArduinomlCompiler {

    private ArduinomlCompiler() {
    }

    public static String compile(Path input) throws IOException {
        return generate(buildModel(CharStreams.fromPath(input)));
    }

    public static String compile(String program) {
        return generate(buildModel(CharStreams.fromString(program)));
    }

    public static App buildModel(CharStream stream) {
        ArduinomlLexer lexer = new ArduinomlLexer(stream);
        lexer.removeErrorListeners();
        lexer.addErrorListener(new StopErrorListener());

        ArduinomlParser parser = new ArduinomlParser(new CommonTokenStream(lexer));
        parser.removeErrorListeners();
        parser.addErrorListener(new StopErrorListener());

        ModelBuilder builder = new ModelBuilder();
        new ParseTreeWalker().walk(builder, parser.root()); // parser.root() is the entry point of the grammar
        return builder.retrieve();
    }

    public static String generate(App app) {
        Visitor<StringBuffer> codeGenerator = new ToWiring();
        app.accept(codeGenerator);
        return codeGenerator.getResult().toString();
    }
}
