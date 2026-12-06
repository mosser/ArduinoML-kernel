grammar Arduinoml;


/******************
 ** Parser rules **
 ******************/

root            :   declaration bricks states EOF;

declaration     :   'application' name=IDENTIFIER;

bricks          :   (sensor|actuator)+;
    sensor      :   'sensor'   location ;
    actuator    :   'actuator' location ;
    location    :   id=IDENTIFIER ':' port=INTEGER;

states          :   state+;
    state       :   initial? name=IDENTIFIER '{'  action* transition* '}';
    action      :   receiver=IDENTIFIER '<=' value=SIGNAL;
    transition  :   sensorList ('is' | 'are') trigger window? '=>' next=IDENTIFIER ;
    sensorList  :   IDENTIFIER ('and' IDENTIFIER)* ;
    trigger     :   level=SIGNAL | pressed='pressed' ;
    window      :   'within' duration=INTEGER 'ms' ;
    initial     :   '->';

/*****************
 ** Lexer rules **
 *****************/

INTEGER         :   [0-9]+;
SIGNAL          :   'HIGH' | 'LOW';
IDENTIFIER      :   LETTER (LETTER | DIGIT | '_')*;

/*************
 ** Helpers **
 *************/

fragment LETTER     : [a-zA-Z];
fragment DIGIT      : [0-9];
NEWLINE             : ('\r'? '\n' | '\r')+      -> skip;
WS                  : ((' ' | '\t')+)           -> skip;     // who cares about whitespaces?
COMMENT             : '#' ~( '\r' | '\n' )*     -> skip;     // Single line comments, starting with a #
