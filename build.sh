#!/bin/bash
# Manual Android build for TV Remote Direct (no Gradle: the sandbox kills
# the Gradle daemon socket). Original script for this project; pipeline
# follows the documented aapt2/javac/d8/zipalign/apksigner pattern and
# the proven ~/workspace/tv-remote-build/build.sh (d8 needs the classes
# jarred first). Usage: ./build.sh (run from ~/workspace/tv-remote-v20)
# v2.1.11: versionCode 42, versionName 2.1.11 — manual keyboard only
# (Nitesh, 2 Dec 2026, partner round on the TV remote): the Type
# dialog NEVER auto-opens when the TV reports a text field — the
# v2.1.10 IME auto-open gate (ImeAutoOpenGate) is deleted, no
# auto-open path survives. The dialog opens only from the manual
# Type toggle or the number-pad keyboard key; typing itself is
# unchanged (the dialog still focuses its field and opens the
# phone keyboard on open, and the numbers keypad still opens the
# NUMERIC keyboard when the user taps Numbers). No channel,
# launch, mirror, HID, tilt, air-mouse, playback, audio, or
# Remote-page changes.
OUT="$PWD/TVRemoteDirect-2.1.11.apk"
# slowed 350 ms -> 900 ms (10 Nov 2026 home test: a held tilt
# fired ~3 keys/sec, too fast to think between steps; deliberate
# single tilts unaffected — neutral return clears the repeat clock).
# v2.1.3: versionCode 34, versionName 2.1.3 — mirror diagnosis:
# a socket close/reset during the ADB handshake now classifies as
# AUTH (the TV closed the connection because this phone's key was
# never allowed), so the tab shows the Allow / Revoke USB debugging
# authorisations fix instead of "the TV did not answer".
# v2.1.2: versionCode 33, versionName 2.1.2 — stillness-gated tilt calibration
# (a moving window restarts; neutral + per-direction counts on the Tilt tab),
# mirror AUTH text names Revoke + plain-words error kept on the tab, channel
# post-launch Back re-check + honest "Switched to" (never claims a switch
# whose digits typed into a text field), air-mouse report counter + 10 s
# synthetic-test auto-stop. Same debug.keystore as v2.0.2 (same signer,
# so 2.1.1 installs over 2.0.2 in place).
# v2.0.9: versionCode 30, versionName 2.0.9 — first-tab text
# cut (Now Playing collapsed by default), channel tile height
# fixed (two-line names clipped at 148dp), mirror resolves the
# TV by name before every start (DHCP churn 8 Nov 2026), Tilt
# tab gets an unmistakable active mode + a live tilt readout.
# v2.0.8: versionCode 29, versionName 2.0.8 — Tilt tab, input-mode
# selector, host-mismatch one-tap fix, main-thread network guard,
# Remote declutter + labels, Channels "Now on" redesign.
# Renumbered 6 Nov 2026 ~22:14 IST: v2.0.3 takes code 20 (Bluetooth
# address), v2.0.4 takes code 21 (bond-before-connect) and v2.0.5
# takes code 23 (TV-switch crash fix) — this build takes 24 so it
# lands after all three. v2.0.3 AND v2.0.4 MERGED into this tree
# (BluetoothAddress + ConnectAll + per-profile addresses +
# auto-switch + one-click Connect; BondFlow + BtHostMismatch +
# bond-before-connect + no auto-prompt + host-mismatch warning);
# v2.0.5 had NOT landed when this build was verified — its merge
# is owed by the parent agent.
# Mirror tab (this build): phone-side scrcpy client + screencap
# stills fallback, 4th bottom-nav tab. No new permissions (ADB is
# plain TCP on INTERNET, already declared).
# Redirected 6 Nov 2026: foreground-service HID keep-alive (the
# bound-only service died when the app left the foreground, so the
# TV only ever saw the phone as "disconnected") + connected
# highlight on the Air-mouse/Gamepad chips. Report-ID-byte change
# DEFERRED (only applies once a link exists).
set -euo pipefail
cd "$(dirname "$0")"

JDK="$HOME/workspace/.jdk17"
BT="$HOME/workspace/android-sdk/build-tools/35.0.0"
ANDROID_JAR="$HOME/workspace/android-sdk/platforms/android-35/android.jar"
export PATH="$JDK/bin:$BT:$PATH"

OUT="$PWD/TVRemoteDirect-2.1.11.apk"
KEYSTORE="$PWD/debug.keystore"
# DIAG BUILD (1.3.0-diag): androidLib pairing engine needs protobuf-java
# (generated Pairingmessage) + BouncyCastle (SslUtil, compilation only).
LIBS="$PWD/libs/protobuf-java-3.24.4.jar:$PWD/libs/bcprov-jdk15on-1.70.jar"

rm -rf build
mkdir -p build/gen build/classes build/dex-out

echo "== generate channel data =="
python3 tools/gen_channels.py \
  "$HOME/workspace/epg-test/world/world-plus-hindi-best.m3u" \
  assets/channels-curated.txt
python3 tools/gen_channels.py \
  "$HOME/workspace/epg-test/world/in-full-2026-10-30.m3u" \
  assets/channels-india.txt

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir res -o build/res.zip

echo "== aapt2 link =="
"$BT/aapt2" link -o build/base-unsigned.apk \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --version-code 42 --version-name 2.1.11 \
  --min-sdk-version 24 --target-sdk-version 35 \
  --java build/gen \
  -A assets \
  build/res.zip

echo "== javac =="
find src build/gen -name '*.java' > build/sources.txt
"$JDK/bin/javac" -nowarn -source 8 -target 8 -encoding UTF-8 \
  -cp "$ANDROID_JAR:$LIBS" -d build/classes @build/sources.txt

echo "== jar classes =="
(cd build/classes && "$JDK/bin/jar" cf ../classes.jar .)

echo "== d8 =="
"$BT/d8" --min-api 24 --lib "$ANDROID_JAR" \
  --output build/dex-out build/classes.jar \
  "$PWD/libs/protobuf-java-3.24.4.jar" "$PWD/libs/bcprov-jdk15on-1.70.jar"

echo "== add classes.dex =="
(cd build/dex-out && "$JDK/bin/jar" uf ../base-unsigned.apk classes.dex)

echo "== zipalign =="
"$BT/zipalign" -f 4 build/base-unsigned.apk build/aligned.apk

if [ ! -f "$KEYSTORE" ]; then
  echo "== generate debug keystore (fresh, this project only) =="
  "$JDK/bin/keytool" -genkeypair -noprompt \
    -keystore "$KEYSTORE" -alias tvremote-direct-debug \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=TV Remote Direct Debug, O=Nitesh Kumar"
fi

echo "== apksigner =="
mkdir -p "$(dirname "$OUT")"
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
  --out "$OUT" build/aligned.apk

echo "== done =="
ls -l "$OUT"
