#!/usr/bin/env bash
set -euo pipefail

# QubeVM source and native binary are pinned together.
QUBEVm_REVISION="7723b0feaab3b24a62b0c2da6959ce02adbd8f86"
QUBEVm_APK_URL="https://github.com/rhn-1k/QubeVM/releases/download/7.1.6/qube-q11.1.3-android-arm64-v8a-release.apk"
QUBEVm_APK_SHA256="37c633b161182e7c600f8401f74429ef6914abb6bef293ab67fb9d72916cb727"

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
WORK_DIR="$(mktemp -d)"
SOURCE_DIR="$WORK_DIR/QubeVM"
APK_PATH="$WORK_DIR/qubevm-arm64.apk"
LIB_DIR="$ROOT_DIR/vm/vendor/qube-android-lib"
NATIVE_DIR="$ROOT_DIR/app/src/vm/jniLibs/arm64-v8a"
ASSET_DIR="$ROOT_DIR/app/src/vm/assets"

trap 'rm -rf "$WORK_DIR"' EXIT
mkdir -p "$ROOT_DIR/vm/vendor" "$NATIVE_DIR" "$ASSET_DIR"

git clone --filter=blob:none https://github.com/rhn-1k/QubeVM.git "$SOURCE_DIR"
git -C "$SOURCE_DIR" fetch --depth 1 origin "$QUBEVm_REVISION"
git -C "$SOURCE_DIR" checkout --detach "$QUBEVm_REVISION"
test "$(git -C "$SOURCE_DIR" rev-parse HEAD)" = "$QUBEVm_REVISION"

rm -rf "$LIB_DIR"
cp -a "$SOURCE_DIR/qube-android-lib" "$LIB_DIR"

# Align upstream module SDK settings with Bekroid's API 35 build toolchain.
# Keep its Android 11 minimum; use verified native libraries from the release.
python3 - "$LIB_DIR/build.gradle" <<'PY'
from pathlib import Path
import sys

path = Path(sys.argv[1])
text = path.read_text()
text = text.replace("compileSdk = 37", "compileSdk = 35")
text = text.replace("targetSdk = 37", "targetSdk = 35")
text = text.replace("    ndkVersion = rootProject.ext.ndkVersion\n", "")
if "compileSdk = 35" not in text or "minSdk = 30" not in text:
    raise SystemExit("QubeVM Gradle configuration did not match the pinned source revision")
path.write_text(text)
PY

# Keep QubeVM's runtime data inside Bekroid's app-specific storage. The upstream
# default points at the shared-storage root, which requires broad all-files access
# on modern Android. Bekroid deliberately does not request that permission.
python3 - "$LIB_DIR/src/main/java/com/max2idea/android/qube/main/QubeApplication.java" "$LIB_DIR/src/main/java/com/max2idea/android/qube/main/QubeSettingsManager.java" "$LIB_DIR/src/main/java/com/max2idea/android/qube/server/SharedFolderServer.java" <<'PY'
from pathlib import Path
import sys

app_path, settings_path, server_path = map(Path, sys.argv[1:])

app = app_path.read_text()
old_package_lookup = """            Package packageObject = context.getClass().getPackage();
            String packageName = packageObject != null && packageObject.getName() != null
                    ? packageObject.getName() : context.getPackageName();"""
new_package_lookup = """            String packageName = context.getPackageName();"""
if app.count(old_package_lookup) != 2:
    raise SystemExit("QubeApplication package lookup did not match the pinned upstream source")
app = app.replace(old_package_lookup, new_package_lookup)

old_app = """    private void setupFolders() {
        Config.storagedir = Environment.getExternalStorageDirectory().toString();
        File folder = new File(getTmpFolder());
        if (!folder.exists() && !folder.mkdirs()) {
            Log.e(TAG, "Could not create temp folder: " + folder.getPath());
        }
    }"""
new_app = """    private void setupFolders() {
        File appStorage = getExternalFilesDir(null);
        if (appStorage == null) {
            appStorage = getFilesDir();
        }
        Config.storagedir = appStorage.getAbsolutePath();
        File folder = new File(getTmpFolder());
        if (!folder.exists() && !folder.mkdirs()) {
            Log.e(TAG, "Could not create temp folder: " + folder.getPath());
        }
    }"""
if old_app not in app:
    raise SystemExit("QubeApplication storage setup did not match the pinned upstream source")
app_path.write_text(app.replace(old_app, new_app))

settings = settings_path.read_text()
old_settings = """    public static String getSharedDir(Context context) {
        String lastDir = Environment.getExternalStorageDirectory().getPath();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getString("sharedDir", lastDir);
    }"""
new_settings = """    public static String getSharedDir(Context context) {
        String lastDir = Config.storagedir;
        if (lastDir == null || lastDir.trim().isEmpty()) {
            java.io.File appStorage = context.getExternalFilesDir(null);
            lastDir = appStorage != null ? appStorage.getAbsolutePath() : context.getFilesDir().getAbsolutePath();
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getString("sharedDir", lastDir);
    }"""
if old_settings not in settings:
    raise SystemExit("QubeSettingsManager shared-folder default did not match the pinned upstream source")
settings_path.write_text(settings.replace(old_settings, new_settings))

server = server_path.read_text()
if "import com.max2idea.android.qube.main.QubeApplication;" not in server:
    server = server.replace(
        "import android.util.Log;\n",
        "import android.util.Log;\n\nimport com.max2idea.android.qube.main.QubeApplication;\n"
    )
old_server = """    public static String getSharedDir() {
        return Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS).getAbsolutePath();
    }"""
new_server = """    public static String getSharedDir() {
        android.content.Context context = QubeApplication.getInstance();
        File downloads = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (downloads == null) {
            downloads = new File(context.getFilesDir(), "Downloads");
        }
        if (!downloads.exists() && !downloads.mkdirs()) {
            Log.e(TAG, "Could not create app-private shared Downloads directory: " + downloads);
        }
        return downloads.getAbsolutePath();
    }"""
if old_server not in server:
    raise SystemExit("SharedFolderServer storage path did not match the pinned upstream source")
server_path.write_text(server.replace(old_server, new_server))
PY

# Keep QubeVM's Material 3 themes separate from Bekroid's desktop theme.
# Without this rename, the application and library both define AppTheme,
# which can silently substitute Bekroid's theme into QubeVM's own screens.
python3 - "$LIB_DIR" <<'PY'
from pathlib import Path
import sys

root = Path(sys.argv[1])
extensions = {".xml", ".java", ".kt", ".txt", ".properties"}
for path in root.rglob("*"):
    if not path.is_file() or path.suffix not in extensions:
        continue
    try:
        source = path.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        continue
    if "AppTheme" in source:
        path.write_text(source.replace("AppTheme", "QubeAppTheme"), encoding="utf-8")
PY

curl --fail --location --retry 3 --retry-delay 2 "$QUBEVm_APK_URL" --output "$APK_PATH"
echo "$QUBEVm_APK_SHA256  $APK_PATH" | sha256sum --check -

# Include all ARM64-host guest backends from the matching upstream package.
unzip -q -j -o "$APK_PATH" 'lib/arm64-v8a/*.so' -d "$NATIVE_DIR"
NATIVE_COUNT="$(find "$NATIVE_DIR" -maxdepth 1 -name '*.so' | wc -l)"
if [ "$NATIVE_COUNT" -lt 2 ]; then
    echo "Expected QubeVM ARM64 QEMU and support libraries were not found."
    exit 1
fi

QEMU_VERSION_ENTRY="$(unzip -Z1 "$APK_PATH" | awk '$0 == "assets/QEMU_VERSION" { print; exit }')"
if [ -z "$QEMU_VERSION_ENTRY" ]; then
    echo "QEMU_VERSION asset was not found in the pinned QubeVM release APK."
    exit 1
fi
unzip -p "$APK_PATH" "$QEMU_VERSION_ENTRY" > "$ASSET_DIR/QEMU_VERSION"
grep -q '^11\.1\.3' "$ASSET_DIR/QEMU_VERSION"

cp "$SOURCE_DIR/COPYING" "$ASSET_DIR/QubeVM-GPL-3.0.txt"
cp "$SOURCE_DIR/VERSION" "$ASSET_DIR/QubeVM-VERSION.txt"

echo "Prepared QubeVM source $QUBEVm_REVISION"
echo "Verified official QubeVM 7.1.6 ARM64 host package"
echo "Packaged native libraries: $NATIVE_COUNT"
