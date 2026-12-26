#!/bin/sh
set -eu
cd "$(dirname "$0")/.."
w=$(mktemp -d)
trap 'rm -rf "$w"' EXIT
cp -R base/counter122/java "$w/src"
cp selection/AnchorStudy.java selection/ProbeStudy.java "$w/src/"
# Diagnostic time range for this isolated build. Never edit installed or packaged source.
sed -i 's/if(now!=due-5000)/if(now>due-5000||now<=due-60000)/' "$w/src/Feedback122.java"
sh base/counter122/parity122/build.sh "$w/src" "$w/build" both
for mode in ${*:-due_1000 seen_1000 strict0 strict1000 strict_inline};do
 python3 -B -m slowstage.flow "$mode" > "$w/events"
 java -Xmx1200m -XX:ActiveProcessorCount=4 "-Djava.library.path=$w/build" -cp "$w/build/classes" com.ethk3.novaonepro.ProbeStudy 4 <"$w/events" >"$w/$mode.csv"
 mv "$w/$mode.csv" slowstage/
done
