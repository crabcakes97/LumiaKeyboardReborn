#!/usr/bin/env bash
# Lumia Keyboard Reborn build. No Gradle. Two editions, shared source:
#   ./build.sh modern   Android 8+  Whisper small/base/tiny bundled,
#                       inline autofill, image paste, Material You,
#                       2,000,000 core English + optional supplemental lexicon, 100k language packs
#   ./build.sh legacy   Android 4.0+ lightweight, no model/native,
#                       25k dictionary, ASCII faces, languages
#   ./build.sh all      both (default)
# Needs JDK 21, Android SDK build-tools 34 + platform android-34,
# kotlinc. Override with ANDROID_SDK / KOTLINC env vars.
# Native Whisper libs: native/build-native.sh (Modern only).
# libs/autofill-1.1.0-classes.jar is AndroidX Autofill 1.1.0
# (Apache 2.0) from Google Maven; its res/ files live in res/.
set -euo pipefail
cd "$(dirname "$0")"

SDK="${ANDROID_SDK:-$HOME/workspace/toolchain/android-sdk}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
KOTLINC="${KOTLINC:-$HOME/workspace/toolchain/kotlinc/bin/kotlinc}"
export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/toolchain/jdk21}"
export PATH="$JAVA_HOME/bin:$PATH"
KOTLIN_STDLIB="$(dirname "$KOTLINC")/../lib/kotlin-stdlib.jar"

mkdir -p build/tmp
# /tmp fills up on this VM and JVM builds silently break. Keep tmp local.
export JAVA_TOOL_OPTIONS="-Djava.io.tmpdir=$PWD/build/tmp"

build_edition() {
    local ed="$1" pkg label minsdk outfile
    if [ "$ed" = modern ]; then
        pkg="com.cronch.wpkeyboard"; label="Lumia Keyboard Reborn"
        minsdk=26; outfile="LumiaKeyboardReborn-Modern-1.1.22.apk"
    else
        pkg="com.cronch.wpkeyboard.legacy"
        label="Lumia Keyboard Reborn Legacy"
        minsdk=14; outfile="LumiaKeyboardReborn-Legacy-1.1.22.apk"
    fi
    echo "== $ed edition ($pkg, minSdk $minsdk) =="
    local B="build/$ed"
    rm -rf "$B" && mkdir -p "$B/src" "$B/gen" "$B/classes"

    # Shared source copy with per-edition Edition flag.
    cp -r src/com "$B/src/"
    local SRC="$B/src/com/cronch/wpkeyboard"
    if [ "$ed" = legacy ]; then
        cat > "$SRC/Edition.kt" <<'EOF'
package com.cronch.wpkeyboard
object Edition {
    const val MODERN = false
    const val LEGACY = true
    const val NAME = "Legacy"
    const val PACKAGE = "com.cronch.wpkeyboard.legacy"
    const val MIN_SDK = 14
}
EOF
        # No inline autofill code or AndroidX classes in Legacy.
        rm "$SRC/InlineAutofill.kt"
        python3 - "$SRC/WpKeyboardService.kt" <<'PYEOF'
import pathlib, sys
p = pathlib.Path(sys.argv[1]); s = p.read_text()
a = s.index("    // INLINE-BEGIN"); b = s.index("    // INLINE-END")
b = s.index("\n", b) + 1
s = s[:a] + s[b:]
s = s.replace("import android.view.inputmethod.InlineSuggestionsRequest\n", "")
s = s.replace("import android.view.inputmethod.InlineSuggestionsResponse\n", "")
p.write_text(s)
PYEOF
    fi

    # Resources copy; Legacy drops autofill res + modern method attrs.
    cp -r res "$B/res"
    if [ "$ed" = legacy ]; then
        rm -rf "$B/res/layout" "$B/res/drawable-v29" \
            "$B/res/values/autofill_values.xml"
        sed -i \
            -e 's/.*supportsInlineSuggestions.*/>/' \
            -e '/supportsSwitchingToNextInputMethod/d' \
            "$B/res/xml/method.xml"
    fi

    # Assets: Modern bundles Whisper models + dictionary. The
    # 2M English list ships as frequency head (25,025 lines) +
    # prebuilt sorted extended blob, so process start skips
    # sorting/encoding ~2M words (1.1.11). Legacy gets the 25k
    # frequency tier + language packs, no model.
    local ASSETS="assets"
    if [ "$ed" = modern ]; then
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
        cp -r assets/. "$ASSETS/"
        for model in ggml-small-q5_1.bin ggml-base-q5_1.bin ggml-tiny-q5_1.bin; do
            if [ -n "${LUMIA_MODEL_ASSETS:-}" ]; then cp "$LUMIA_MODEL_ASSETS/$model" "$ASSETS/$model"; fi
            test -s "$ASSETS/$model" || { echo "Missing licensed offline model $model"; exit 1; }
        done
        head -n 25025 assets/words.txt > "$ASSETS/words.txt"
        python3 tools/build-extended-blob.py assets/words.txt \
            "$ASSETS/extended_blob.bin" "$ASSETS/extended_offsets.bin"
        test -f lexicon/english-supplemental.txt || { echo 'Modern supplemental lexicon missing'; exit 1; }
        python3 tools/build-supplemental-blob.py assets/words.txt \
            lexicon/english-supplemental.txt "$ASSETS/supplemental_blob.lxs" \
            "$ASSETS/supplemental_offsets.lxs"
        cp docs/SUPPLEMENTAL-LEXICON-ATTRIBUTION.txt "$ASSETS/supplemental-lexicon-attribution.txt"
        test -f lexicon/context_en.ctx || { echo 'Modern offline context index missing'; exit 1; }
        cp lexicon/context_en.ctx "$ASSETS/context_en.ctx"
        cp docs/CONTEXT-MODEL-ATTRIBUTION.txt "$ASSETS/context-model-attribution.txt"
    fi
    if [ "$ed" = legacy ]; then
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
        head -n 25025 assets/words.txt > "$ASSETS/words.txt"
        # Legacy language packs capped at 50k each (Modern 100k).
        for f in assets/words_*.txt; do
            head -n 50000 "$f" > "$ASSETS/$(basename "$f")"
        done
    fi

    cp docs/UNICODE-CLDR-LICENSE.txt "$ASSETS/unicode-cldr-license.txt"

    # Manifest per edition.
    local MANIFEST="AndroidManifest.xml"
    if [ "$ed" = legacy ]; then
        MANIFEST="$B/AndroidManifest.xml"
        sed \
            -e "s/package=\"com.cronch.wpkeyboard\"/package=\"$pkg\"/" \
            -e "s/android:minSdkVersion=\"26\"/android:minSdkVersion=\"14\"/" \
            -e 's/android:name="\./android:name="com.cronch.wpkeyboard./g' \
            -e "s/Lumia Keyboard Reborn\"/$label\"/g" \
            -e "s/com.cronch.wpkeyboard.clipimages/$pkg.clipimages/" \
            -e '/android.permission.INTERNET/d' \
            AndroidManifest.xml > "$MANIFEST"
    fi

    echo "-- resources"
    "$BT/aapt2" compile --dir "$B/res" -o "$B/res.zip"
    local EXTRA=()
    if [ "$ed" = modern ]; then
        EXTRA=(--extra-packages androidx.autofill -0 lxs -0 ctx)
    fi
    "$BT/aapt2" link \
        -o "$B/unsigned.apk" \
        -I "$ANDROID_JAR" \
        --manifest "$MANIFEST" \
        --java "$B/gen" \
        "${EXTRA[@]}" \
        -A "$ASSETS" \
        "$B/res.zip"

    echo "-- kotlin"
    local CP="$ANDROID_JAR"
    if [ "$ed" = modern ]; then CP="$CP:libs/autofill-1.1.0-classes.jar"; fi
    "$KOTLINC" -classpath "$CP" -d "$B/classes" "$SRC"/*.kt
    # Generated R classes (app + androidx.autofill on Modern).
    if find "$B/gen" -name '*.java' | grep -q .; then
        find "$B/gen" -name '*.java' > "$B/gen-sources.txt"
        javac --release 8 -cp "$ANDROID_JAR" -d "$B/classes" @"$B/gen-sources.txt"
    fi

    echo "-- dex (min-api $minsdk)"
    (cd "$B/classes" && zip -qr ../classes.jar .)
    local DEX_INPUTS=("$B/classes.jar" "$KOTLIN_STDLIB")
    if [ "$ed" = modern ]; then
        DEX_INPUTS+=("libs/autofill-1.1.0-classes.jar")
    fi
    # Kotlin 2.1 requires an updated D8. Provide the official R8 jar.
    if [ -n "${D8_JAR:-}" ]; then
        java -cp "$D8_JAR" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --min-api "$minsdk" \
            --output "$B" "${DEX_INPUTS[@]}"
    else
        "$BT/d8" --lib "$ANDROID_JAR" --min-api "$minsdk" \
            --output "$B" "${DEX_INPUTS[@]}"
    fi
    python3 - "$B/classes.dex" <<'PYEOF'
import struct, sys
d = open(sys.argv[1], 'rb').read(112)
methods = struct.unpack('<I', d[88:92])[0]
print(f"   dex method refs: {methods} (limit 65536)")
assert methods < 65536, "method limit exceeded, multidex needed"
PYEOF

    echo "-- package"
    cp "$B/unsigned.apk" "$B/with-dex.apk"
    (cd "$B" && zip -q with-dex.apk classes.dex)
    if [ "$ed" = modern ]; then
        # Native Whisper libs, stored uncompressed.
        zip -q -0 "$B/with-dex.apk" \
            lib/arm64-v8a/libcronchwhisper.so \
            lib/armeabi-v7a/libcronchwhisper.so
    fi
    "$BT/zipalign" -f -p 4 "$B/with-dex.apk" "$B/aligned.apk"

    : "${LUMIA_SIGNING_PASSWORD:?Set LUMIA_SIGNING_PASSWORD locally for the dev keystore}"
    export LUMIA_SIGNING_PASSWORD
    local signing_key="${LUMIA_SIGNING_KEYSTORE:-wpkeyboard.keystore}"
    if [ ! -f "$signing_key" ] && [ -n "${LUMIA_SIGNING_KEYSTORE:-}" ]; then
        echo "Provided signing keystore not found"; exit 1
    fi
    if [ ! -f "$signing_key" ]; then
        echo "-- new dev keystore"
        keytool -genkeypair -keystore "$signing_key" -alias wpkeyboard \
            -keyalg RSA -keysize 2048 -validity 10000 \
            -storepass:env LUMIA_SIGNING_PASSWORD -keypass:env LUMIA_SIGNING_PASSWORD \
            -dname "CN=WP Keyboard Dev, O=crabcakes97" >/dev/null 2>&1
    fi
    "$BT/apksigner" sign \
        --ks "$signing_key" --ks-pass env:LUMIA_SIGNING_PASSWORD \
        --key-pass env:LUMIA_SIGNING_PASSWORD \
        --out "$outfile" "$B/aligned.apk"
    rm -f "$outfile.idsig"

    echo "-- verify $outfile"
    "$BT/apksigner" verify --print-certs "$outfile" > "$B/certs.txt"
    head -3 "$B/certs.txt"
    "$BT/aapt2" dump badging "$outfile" > "$B/badging.txt"
    grep -E "^package|sdkVersion|targetSdkVersion|application-label:" \
        "$B/badging.txt" || head -8 "$B/badging.txt"
    if [ "$ed" = modern ]; then
        python3 - "$outfile" <<'PYEOF'
import pathlib, sys, zipfile
p = pathlib.Path(sys.argv[1])
assert p.stat().st_size <= 450_000_000, "Modern APK exceeds Kyle's 450 MB ceiling"
with zipfile.ZipFile(p) as z:
    for name in ("assets/supplemental_blob.lxs", "assets/supplemental_offsets.lxs"):
        assert name in z.namelist(), "Supplemental asset missing from Modern APK"
        assert z.getinfo(name).compress_type == zipfile.ZIP_STORED, "Supplemental asset must be memory-mappable"
    assert z.getinfo("assets/supplemental_offsets.lxs").file_size == 12_000_004, "Expected exactly 3,000,000 extra entries"
    assert z.getinfo("assets/context_en.ctx").compress_type == zipfile.ZIP_STORED, "Context asset must be memory-mappable"
PYEOF
    fi
    ls -l "$outfile"
    sha256sum "$outfile"
}

case "${1:-all}" in
    modern) build_edition modern ;;
    legacy) build_edition legacy ;;
    all) build_edition modern; build_edition legacy
         cp -f LumiaKeyboardReborn-Modern-1.1.22.apk \
             LumiaKeyboardReborn-1.1.22.apk ;;
    *) echo "usage: $0 [modern|legacy|all]"; exit 1 ;;
esac
