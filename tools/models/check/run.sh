#!/bin/bash
# Compares the game's model drawing with Blockbench for every model at rest and at a few animation times.
#   tools/models/check/run.sh <blockbench dir> [resources dir]
set -u
HERE=$(cd "$(dirname "$0")" && pwd)
BB=$1
RES=${2:-$HERE/../../../26.3/src/main/resources}
OUT=$(mktemp -d)
L=$HOME/.gradle/caches/modules-2/files-2.1
LIBS=$(ls $L/org.joml/joml/*/*/joml-*.jar | grep -v sources | tail -1):$(ls $L/com.google.code.gson/gson/*/*/gson-*.jar | grep -v sources | tail -1)
javac -nowarn -d $OUT -cp $LIBS $HERE/stub/com/mojang/blaze3d/vertex/*.java $HERE/../../../26.3/src/main/java/com/nightshade/cosmetic/MeshModel.java $HERE/src/MeshDump.java 2>&1 | grep -v "Picked up"
fail=0
for f in $HERE/../bbmodel/*.bbmodel; do
  id=$(basename $f .bbmodel)
  anims=$(python3 -c "import json,sys;print(' '.join(a['name'].split('.')[-1] for a in json.load(open('$f')).get('animations',[])))")
  for spec in "0" $(for a in $anims; do echo "0.27:$a 0.83:$a 1.61:$a"; done); do
    t=${spec%%:*}; a=${spec#*:}; [ "$a" = "$spec" ] && a=""
    node $HERE/check.js "$BB" $HERE/../bbmodel "$RES" "$OUT:$LIBS:$RES" $id $t $a 2>&1 | grep -v "Picked up" || fail=1
  done
done
for f in $HERE/../bbmodel_mesh/*.bbmodel; do   # mesh wings: the shape at rest (their animations are added at build time)
  [ -e "$f" ] || continue
  node $HERE/check.js "$BB" $HERE/../bbmodel_mesh "$RES" "$OUT:$LIBS:$RES" $(basename $f .bbmodel) 0 2>&1 | grep -v "Picked up" || fail=1
done
rm -rf $OUT
exit $fail
