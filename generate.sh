#!/usr/bin/env sh
set -eu

# Every path below is relative to the repository root
cd "$(dirname "$0")"

usage() {
    printf 'Usage: bash generate.sh [--external] <1|2|3|4|--all>\n' >&2
    printf '  default     embedded Java DSL  -> build/<scenario>/<scenario>.ino\n' >&2
    printf '  --external  ANTLR external DSL -> build/external/<scenario>/<scenario>.ino\n' >&2
}

implementation="embedded"
if [ "$#" -eq 2 ] && [ "$1" = "--external" ]; then
    implementation="external"
    shift
fi

if [ "$#" -ne 1 ]; then
    usage
    exit 2
fi

case "$1" in
    1|2|3|4)
        scenarios="$1"
        ;;
    --all)
        scenarios="1 2 3 4"
        ;;
    *)
        printf 'Unknown scenario: %s\n' "$1" >&2
        usage
        exit 2
        ;;
esac

mvn -f kernels/jvm/pom.xml clean install
if [ "$implementation" = "external" ]; then
    mvn -f externals/antlr/pom.xml clean package
else
    mvn -f embeddeds/java/pom.xml clean package
fi

for scenario in $scenarios; do
    case "$scenario" in
        1) name="simple_alarm" ;;
        2) name="dual_check_alarm" ;;
        3) name="state_based_alarm" ;;
        4) name="multi_state_alarm" ;;
    esac

    printf 'Generating scenario %s (%s): %s\n' "$scenario" "$implementation" "$name"
    if [ "$implementation" = "external" ]; then
        sketch_dir="build/external/$name"
        mkdir -p "$sketch_dir"
        mvn -q -f externals/antlr/pom.xml exec:java \
            "-Dexec.args=externals/antlr/src/main/resources/scenarios/$name.arduinoml $sketch_dir/$name.ino"
    else
        sketch_dir="build/$name"
        mkdir -p "$sketch_dir"
        mvn -q -f embeddeds/java/pom.xml exec:java "-Dexec.args=$scenario" > "$sketch_dir/$name.ino"
    fi
done
