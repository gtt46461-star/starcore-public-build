# Shared bridge for offline JVM controls. Sourced by run.sh and study.sh.
vendor="${STARCORE_R33_PLAN_ROOT:?}/B01/tests/host_runtime/vendor"
(
cd "$vendor"
echo 'e7c2a48e8515ba1f49fa637d57b4e2f590b3f5bd97407ac699c3aa5efb1204a9  slf4j-api-2.0.13.jar
8962a107b4a8bdf80b6c17e470cd3614ad3329643833ff5cf0c60c7dce9deaac  slf4j-nop-2.0.13.jar
6dc7464e3803648d3ff18a7359bab6adf079fcd8495b18991f6f5edcb8ac6e3b  sqlite-jdbc-3.46.1.0.jar' | sha256sum -c -
)
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$vendor/slf4j-api-2.0.13.jar:$vendor/slf4j-nop-2.0.13.jar:$vendor/sqlite-jdbc-3.46.1.0.jar:${HOST_CASE_CP:?}"
mapfile -t sources < <(find "$directory" -type f -name '*.java')
javac -encoding UTF-8 -proc:none -cp "$cp" -d "$out" "${sources[@]}"
