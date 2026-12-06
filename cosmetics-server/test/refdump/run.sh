#!/bin/bash
# Rebuilds test/shop_ref.json from the 26.3 client's offline shop rotation (Catalog.java + Shop.java, server shop switched off).
set -e
HERE=$(cd "$(dirname "$0")" && pwd); OUT=$(mktemp -d); SRC=$HERE/../../../26.3/src/main/java/com/nightshade/cosmetic
G=$(ls ~/.gradle/caches/modules-2/files-2.1/com.google.code.gson/gson/*/*/gson-*.jar | grep -v sources | tail -1)
javac -nowarn -d $OUT -cp $G $SRC/Catalog.java $SRC/Shop.java $HERE/CloudSync.java $HERE/RefDump.java
java -cp $OUT:$G com.nightshade.cosmetic.RefDump 20400 420 1 > $HERE/../shop_ref.json
rm -rf $OUT
