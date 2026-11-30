#!/usr/bin/env sh
set -eu

usage() {
    printf 'Usage: bash generate.sh <1|2|3|4|--all>\n' >&2
}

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
mvn -f embeddeds/java/pom.xml clean package

for scenario in $scenarios; do
    case "$scenario" in
        1) name="simple_alarm" ;;
        2) name="dual_check_alarm" ;;
        3) name="state_based_alarm" ;;
        4) name="multi_state_alarm" ;;
    esac

    sketch_dir="build/$name"
    sketch_path="$sketch_dir/$name.ino"
    mkdir -p "$sketch_dir"

    printf 'Generating scenario %s: %s\n' "$scenario" "$name"
    mvn -q -f embeddeds/java/pom.xml exec:java "-Dexec.args=$scenario" > "$sketch_path"
done
