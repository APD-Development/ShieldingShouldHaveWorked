#!/bin/bash
# Old build makes a save, new build is installed over it, new build must continue the save. See apd-upgrade-save-check.yml.
set -u
T="$1"
PKG=com.charltonchris29.adhdpixeldungeon.indev
CLS=com.shatteredpixel.shatteredpixeldungeon.android.UpgradeSaveDeviceTest
adb logcat -c
adb logcat -v time > logcat-upgrade.txt &
LC=$!
fail(){ echo "UPGRADE CHECK FAILED: $1"; kill $LC 2>/dev/null; exit 1; }
adb uninstall "$PKG" >/dev/null 2>&1 || true
adb uninstall "$PKG.test" >/dev/null 2>&1 || true
echo "=== install OLD build ==="
adb install "$T/old/debug.apk" || fail "old install"
adb shell dumpsys package "$PKG" | grep -E "versionCode|versionName|lastUpdateTime" | head -4
adb install "$T/new/tests.apk" || fail "test apk install"
RUNNER=$(adb shell pm list instrumentation | tr -d '\r' | grep "target=$PKG)" | head -1 | sed -E 's/^instrumentation:([^ ]+) .*/\1/')
echo "runner: $RUNNER"
[ -n "$RUNNER" ] || fail "no instrumentation for $PKG"
echo "=== OLD build creates a save ==="
adb shell am instrument -w -e apdUpgradeStep create -e class "$CLS#oldBuildCreatesASave" "$RUNNER" | tee "$T/step-create.txt"
grep -q "OK (1 test)" "$T/step-create.txt" || fail "old build did not create the save"
adb shell am force-stop "$PKG"
echo "=== install NEW build over it (update in place, data kept) ==="
adb install -r "$T/new/debug.apk" || fail "update install"
adb shell dumpsys package "$PKG" | grep -E "versionCode|versionName|lastUpdateTime" | head -4
echo "=== NEW build continues the old save ==="
adb shell am instrument -w -e apdUpgradeStep load -e class "$CLS#newBuildContinuesTheOldSave" "$RUNNER" | tee "$T/step-load.txt"
grep -q "OK (1 test)" "$T/step-load.txt" || fail "new build did not continue the old save"
adb logcat -d -v time | grep -a "APDUPG" | tee "$T/upgrade-markers.txt"
echo "=== NEW build shows ADHDPD on the renamed screens ==="
adb shell am instrument -w -e class com.shatteredpixel.shatteredpixeldungeon.android.BrandNameDeviceTest "$RUNNER" | tee "$T/step-brand.txt"
grep -q "OK (1 test)" "$T/step-brand.txt" || fail "renamed screens check"
adb logcat -d -v time | grep -a "APDBRAND" | tee "$T/brand-markers.txt"
kill $LC 2>/dev/null
echo "UPGRADE CHECK PASSED"
