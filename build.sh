#!/usr/bin/env bash
# Lumia Keyboard Reborn build. No Gradle. Two editions, shared source:
#   ./build.sh modern   Android 8+  Whisper Small bundled,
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
        minsdk=26; outfile="LumiaKeyboardReborn-Modern-1.1.42.apk"

    else
        pkg="com.cronch.wpkeyboard.legacy"
        label="Lumia Keyboard Reborn Legacy"
        minsdk=14; outfile="LumiaKeyboardReborn-Legacy-1.1.42.apk"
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
        rm "$SRC/InlineAutofill.kt" "$SRC/WhisperGpu.kt"
        sed -i '/const val VOICE_GPU/d' "$SRC/Prefs.kt"
        sed -i '/GPU-SETTINGS-BEGIN/,/GPU-SETTINGS-END/d' "$SRC/SettingsActivity.kt"
        sed -i 's/WhisperGpu.transcribe(this, /WhisperNative.transcribe(/' "$SRC/WpKeyboardService.kt"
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
    # Optional reproducible .24 QA path: use only unchanged payload entries
    # from the exact signed .23 baseline APKs. No old dex, manifest, resources
    # or signature metadata are copied. Baseline SHA is checked before use.
    local ASSETS="assets"
    local baseline=""
    if [ -n "${LUMIA_BASELINE35_APKS:-}" ]; then
        local expected
        if [ "$ed" = modern ]; then
            baseline="$LUMIA_BASELINE35_APKS/LumiaKeyboardReborn-Modern-1.1.35.apk"
            expected=a4b0c11b79d1067fbd77a3ccfa3b0e56d574a6be5a8c859cf7473204d2ea4255
        else
            baseline="$LUMIA_BASELINE35_APKS/LumiaKeyboardReborn-Legacy-1.1.35.apk"
            expected=17a089d0f416ab92a949c6dce8e63876ea143632cf5ad9be7b5be7628115a0b6
        fi
        test -f "$baseline"
        [ "$(sha256sum "$baseline" | awk '{print $1}')" = "$expected" ] || { echo "Exact .35 baseline hash check failed"; exit 1; }
        baseline="$(realpath "$baseline")"
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
    elif [ -n "${LUMIA_BASELINE34_APKS:-}" ]; then
        local expected
        if [ "$ed" = modern ]; then
            baseline="$LUMIA_BASELINE34_APKS/LumiaKeyboardReborn-Modern-1.1.34.apk"
            expected=45bb0a2669d186c6fd505d8add1f8a9799cef3c7f328c32ecae2872b40ef3e66
        else
            baseline="$LUMIA_BASELINE34_APKS/LumiaKeyboardReborn-Legacy-1.1.34.apk"
            expected=9713b7a23ad5442db598e0a8eafd387fd4e5ac0707500ec11e2516b1d3f4ea81
        fi
        test -f "$baseline"
        [ "$(sha256sum "$baseline" | awk '{print $1}')" = "$expected" ] || { echo "Exact .34 baseline hash check failed"; exit 1; }
        baseline="$(realpath "$baseline")"
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
    elif [ -n "${LUMIA_BASELINE28_APKS:-}" ]; then
        local expected
        if [ "$ed" = modern ]; then
            baseline="$LUMIA_BASELINE28_APKS/LumiaKeyboardReborn-Modern-1.1.28.apk"
            expected=a200d049e24617a65b3ee92257a9f96cb740d01ad4546942ee1fb2a2d8159f9a
        else
            baseline="$LUMIA_BASELINE28_APKS/LumiaKeyboardReborn-Legacy-1.1.28.apk"
            expected=f6fc7bbcf1f7f2faf836fc554fd846a92c0b8435cc6851ab69b052496999e935
        fi
        test -f "$baseline"
        [ "$(sha256sum "$baseline" | awk '{print $1}')" = "$expected" ] || { echo "Exact .28 baseline hash check failed"; exit 1; }
        baseline="$(realpath "$baseline")"
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
    elif [ -n "${LUMIA_BASELINE25_APKS:-}" ]; then
        local expected
        if [ "$ed" = modern ]; then
            baseline="$LUMIA_BASELINE25_APKS/LumiaKeyboardReborn-Modern-1.1.25.apk"
            expected=b49ef6d210486b12941335f6b7bf7c9a04c10843b2519309fc52e37fce9accef
        else
            baseline="$LUMIA_BASELINE25_APKS/LumiaKeyboardReborn-Legacy-1.1.25.apk"
            expected=82806bc17e79f03cfb7c31ae70ca50bd5f443eed32c3609d02c105a49603f492
        fi
        test -f "$baseline"
        [ "$(sha256sum "$baseline" | awk '{print $1}')" = "$expected" ] || { echo "Exact .25 baseline hash check failed"; exit 1; }
        baseline="$(realpath "$baseline")"
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
    elif [ -n "${LUMIA_BASELINE23_APKS:-}" ]; then
        local expected
        if [ "$ed" = modern ]; then
            baseline="$LUMIA_BASELINE23_APKS/LumiaKeyboardReborn-Modern-1.1.23.apk"
            expected=18589d4a433819ba45f20d2043af0a3ab390bbed8ee2e9e7a934c69dce40baed
        else
            baseline="$LUMIA_BASELINE23_APKS/LumiaKeyboardReborn-Legacy-1.1.23.apk"
            expected=7fd0e54158c053844d4da6334fcd305555700b336571367624dafa2390da31cb
        fi
        test -f "$baseline"
        [ "$(sha256sum "$baseline" | awk '{print $1}')" = "$expected" ] ||
            { echo "Exact .23 baseline hash check failed"; exit 1; }
        baseline="$(realpath "$baseline")"
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
    elif [ "$ed" = modern ]; then
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
        cp -r assets/. "$ASSETS/"
        # Only Small is included in the staged Modern payload.
        rm -f "$ASSETS/ggml-base-q5_1.bin" "$ASSETS/ggml-tiny-q5_1.bin"
        for model in ggml-small-q5_1.bin; do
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
    if [ "$ed" = legacy ] && [ -z "$baseline" ]; then
        ASSETS="$B/assets"; mkdir -p "$ASSETS"
        head -n 25025 assets/words.txt > "$ASSETS/words.txt"
        # Legacy language packs capped at 50k each (Modern 100k).
        for f in assets/words_*.txt; do
            head -n 50000 "$f" > "$ASSETS/$(basename "$f")"
        done
    fi

    # New Russian data is a separate CC-BY-SA 4.0 licensed wordlist.
    # Stage it even when reproducibly importing the unchanged baseline.
    if [ "$ed" = legacy ]; then
        head -n 50000 assets/words_ru.txt > "$ASSETS/words_ru.txt"
    else
        cp assets/words_ru.txt "$ASSETS/words_ru.txt"
    fi
    cp docs/RUSSIAN-LEXICON-ATTRIBUTION.txt "$ASSETS/russian-lexicon-attribution.txt"
    cp docs/UNICODE-CLDR-LICENSE.txt "$ASSETS/unicode-cldr-license.txt"
    cp docs/UNICODE-GRAPHEME-LICENSE.txt "$ASSETS/unicode-grapheme-license.txt"
    if [ -f docs/UNICODE-EMOJI-LICENSE.txt ]; then
        cp docs/UNICODE-EMOJI-LICENSE.txt "$ASSETS/unicode-emoji-license.txt"
    fi
    if [ -f docs/EMOJI-CATALOG-PROVENANCE.md ]; then
        cp docs/EMOJI-CATALOG-PROVENANCE.md "$ASSETS/emoji-catalog-provenance.md"
    fi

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
            -e '/GPU-WORKER-BEGIN/,/GPU-WORKER-END/d' \
            -e '/android.permission.INTERNET/d' \
            AndroidManifest.xml > "$MANIFEST"
    fi

    echo "-- resources"
    "$BT/aapt2" compile --dir "$B/res" -o "$B/res.zip"
    local EXTRA=()
    if [ "$ed" = modern ]; then
        EXTRA=(--extra-packages androidx.autofill -0 lxs -0 ctx -0 bin)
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
    if [ -n "$baseline" ]; then
        python3 - "$baseline" "$B/with-dex.apk" <<'PYEOF'
import copy, hashlib, pathlib, shutil, sys, zipfile
base, target = sys.argv[1:]
with zipfile.ZipFile(base) as old, zipfile.ZipFile(target, 'a', allowZip64=False) as new:
    names = set(new.namelist())
    count = 0
    for info in old.infolist():
        name = info.filename
        if not name.startswith(('assets/', 'lib/')) or info.is_dir():
            continue
        if name in {'assets/ggml-base-q5_1.bin','assets/ggml-tiny-q5_1.bin'}:
            continue
        assert not name.startswith('/') and '..' not in pathlib.PurePosixPath(name).parts
        if name in names:
            # .24 has no new models, corpora, native or source attribution
            # assets. Every overlapping entry must be identical.
            assert old.read(name) == new.read(name), f"Unexpected duplicate payload {name}"
            continue
        # Preserve exact content and original compression type (models/native
        # and mmap data stored; compressed large extended blobs deflated).
        with old.open(info) as source, new.open(copy.copy(info), 'w') as dest:
            shutil.copyfileobj(source, dest, 1024 * 1024)
        count += 1
    print(f"Imported {count} exact baseline asset/library entries")
PYEOF
    elif [ "$ed" = modern ]; then
        # Native Whisper libs, stored uncompressed.
        zip -q -0 "$B/with-dex.apk" \
            lib/arm64-v8a/libcronchwhisper.so \
            lib/armeabi-v7a/libcronchwhisper.so
    fi
    if [ "$ed" = modern ]; then
        test -f lib/arm64-v8a/libcronchwhispervk.so
        [ "$(sha256sum lib/arm64-v8a/libcronchwhispervk.so | awk '{print $1}')" = "84f929f0726917032636d70b9047c1e1d6ce9edd2e5b8f5dd4043d58d5bde2df" ] || { echo "Unexpected GPU ELF hash"; exit 1; }
        zip -q -0 "$B/with-dex.apk" lib/arm64-v8a/libcronchwhispervk.so
    fi
    "$BT/zipalign" -f -p 4 "$B/with-dex.apk" "$B/aligned.apk"
    "$BT/zipalign" -c -p 4 "$B/aligned.apk"

    if [ "${LUMIA_UNSIGNED_ONLY:-0}" = 1 ]; then
        local qaapk="$B/${outfile%.apk}-UNSIGNED.apk"
        cp "$B/aligned.apk" "$qaapk"
        "$BT/aapt2" dump badging "$qaapk" > "$B/badging-unsigned.txt"
        grep -E "^package|sdkVersion|targetSdkVersion|application-label:" "$B/badging-unsigned.txt"
        python3 - "$qaapk" "$ed" "$baseline" <<'PYEOF'
import hashlib, pathlib, sys, zipfile
apk,edition,base=sys.argv[1:]
def digest(z,name):
    h=hashlib.sha256()
    with z.open(name) as f:
        for block in iter(lambda: f.read(1024*1024),b''): h.update(block)
    return h.hexdigest()
with zipfile.ZipFile(apk) as z:
    assert z.testzip() is None
    assert 'classes.dex' in z.namelist()
    if edition == 'modern':
        assert pathlib.Path(apk).stat().st_size <= 450_000_000
        for name in ('assets/context_en.ctx','assets/supplemental_blob.lxs',
            'assets/supplemental_offsets.lxs','assets/ggml-small-q5_1.bin',
            'lib/arm64-v8a/libcronchwhisper.so','lib/armeabi-v7a/libcronchwhisper.so'):
            assert z.getinfo(name).compress_type == zipfile.ZIP_STORED, name
        assert z.getinfo('assets/supplemental_offsets.lxs').file_size == 12_000_004
        assert z.getinfo('assets/ggml-small-q5_1.bin').file_size == 190_085_487
        assert digest(z,'assets/ggml-small-q5_1.bin') == 'ae85e4a935d7a567bd102fe55afc16bb595bdb618e11b2fc7591bc08120411bb'
    retired = {'assets/ggml-base-q5_1.bin','assets/ggml-tiny-q5_1.bin'}
    assert not retired & set(z.namelist()), 'Retired Whisper payload present'
    if base:
        with zipfile.ZipFile(base) as old:
            count=0
            for info in old.infolist():
                if not info.is_dir() and info.filename.startswith(('assets/','lib/')):
                    n=info.filename
                    if n in retired: continue
                    assert z.getinfo(n).compress_type == info.compress_type, n
                    assert digest(z,n)==digest(old,n), n
                    count+=1
            old_assets = {i.filename for i in old.infolist() if not i.is_dir() and i.filename.startswith(('assets/','lib/'))}
            new_assets = {i.filename for i in z.infolist() if not i.is_dir() and i.filename.startswith(('assets/','lib/'))}
            import os
            expected_extra = {'assets/words_ru.txt','assets/russian-lexicon-attribution.txt'} | ({'lib/arm64-v8a/libcronchwhispervk.so'} if edition == 'modern' else set())
            assert (old_assets - retired) | expected_extra == new_assets, "Unexpected asset/library set change"
            if edition == 'modern':
                assert z.getinfo('lib/arm64-v8a/libcronchwhispervk.so').compress_type == zipfile.ZIP_STORED
            expected_ru = pathlib.Path('assets/words_ru.txt').read_bytes().splitlines(keepends=True)
            expected_ru = expected_ru if edition == 'modern' else expected_ru[:50000]
            assert z.read('assets/words_ru.txt') == b''.join(expected_ru)
            assert z.read('assets/russian-lexicon-attribution.txt') == pathlib.Path('docs/RUSSIAN-LEXICON-ATTRIBUTION.txt').read_bytes()
            print(f"Verified {count} exact baseline asset/library SHA-256, compression and set matches")
    assert not any(n.startswith('META-INF/') and n.upper().endswith(('.RSA','.DSA','.EC','.SF')) for n in z.namelist())
PYEOF
        ls -l "$qaapk"
        sha256sum "$qaapk"
        return
    fi

    : "${LUMIA_SIGNING_PASSWORD:?Set LUMIA_SIGNING_PASSWORD locally for the dev keystore}"
    export LUMIA_SIGNING_PASSWORD
    : "${LUMIA_SIGNING_KEYSTORE:?Use the explicit existing Lumia release keystore}"
    local signing_key="$LUMIA_SIGNING_KEYSTORE"
    test -f "$signing_key" || { echo "Existing release keystore missing; refusing to generate a new key"; exit 1; }

    # Refuse even signing with a mismatched or multi-certificate store.
    expected_cert=a9e86cf19cfc16b18010136bbe9e25bfc513c757acbc9c7b3ebe3d4e4c51dee9
    actual_cert=$(LC_ALL=C keytool -list -v -keystore "$signing_key" \
        -storepass:env LUMIA_SIGNING_PASSWORD 2>/dev/null |
        awk '/SHA256:/{print $2}' | tr -d ':' | tr '[:upper:]' '[:lower:]')
    [ "$actual_cert" = "$expected_cert" ] ||
        { echo "Keystore certificate is not the CRONCH Labs release certificate v2 (1.1.35+)"; exit 1; }

    "$BT/apksigner" sign \
        --ks "$signing_key" --ks-pass env:LUMIA_SIGNING_PASSWORD \
        --key-pass env:LUMIA_SIGNING_PASSWORD \
        --out "$outfile" "$B/aligned.apk"
    rm -f "$outfile.idsig"

    echo "-- verify $outfile"
    "$BT/apksigner" verify --print-certs "$outfile" > "$B/certs.txt"
    grep -Fq 'SHA-256 digest: a9e86cf19cfc16b18010136bbe9e25bfc513c757acbc9c7b3ebe3d4e4c51dee9' "$B/certs.txt" ||
        { rm -f "$outfile"; echo "Unexpected signing certificate; signed output discarded"; exit 1; }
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
         if [ "${LUMIA_UNSIGNED_ONLY:-0}" != 1 ]; then
             cp -f LumiaKeyboardReborn-Modern-1.1.42.apk LumiaKeyboardReborn-1.1.42.apk
         fi ;;
    *) echo "usage: $0 [modern|legacy|all]"; exit 1 ;;
esac
