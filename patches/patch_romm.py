#!/usr/bin/env python3
"""Add RomM to a NetherSX2 APK: stream the PS2 games of a RomM server and sync their saves.

Most of the code is an APK of its own (romm/part), which goes into the assets. The app gets a few
classes that load it (romm/loader), an entry for RomM in its menu, and two calls: where the menu of a
game opens and where a game has started. Build both first:

  romm/RomM-On-Demand/android/build-libromm.sh arm64-v8a romm/sdk
  (cd romm && ./gradlew :part:assembleRelease :loader:dex)

The result has its own app ID, so it installs beside NetherSX2. It also has the rest of this repository:
the current game database, cheats and controllers, the fixes since release 2.2n, and what
patch_root_storage.py and patch_ra_host.py do. The second one needs classes that release 2.2n doesn't
have, and is skipped there.
"""
from __future__ import annotations

import argparse
import re
import shutil
import tempfile
import zipfile
from pathlib import Path

import patch_ra_host
import patch_root_storage
from patch_root_storage import align_apk, find_smali_root, run, tool_cmd

PKG = "xyz.aethersx2.android"
ROMM_PKG = "io.github.theprismsystem.nethersx2romm"
KIT = "io.github.theprismsystem.romm"
LOADER = "io.github.theprismsystem.nethersx2.loader"
APP_NAME = "NetherSX2 RomM"
MIN_SDK = 30  # Android 11, the first that can load the part's resources

REPO_ROOT = Path(__file__).resolve().parent.parent
PART_APK = REPO_ROOT / "romm/part/build/outputs/apk/release/part-release.apk"
LOADER_DEX = REPO_ROOT / "romm/loader/build/dex/classes.dex"

DATA_FILES = {
    "GameIndex[merged].yaml": "GameIndex.yaml",
    "assets/cheats_ni.zip": "cheats_ni.zip",
    "assets/cheats_ws.zip": "cheats_ws.zip",
    "assets/game_controller_db.txt": "game_controller_db.txt",
}

# Changes to libemucore.so. decomp/Hackify.bat has more of them, which release 2.2n already contains.
NATIVE_FIXES = {
    # Scarface never got its hash sent to RetroAchievements, because of a zero-length check.
    0x81B264: (bytes.fromhex("e80000b4"), bytes.fromhex("04000014")),
    # The library compares the app's ID with NetherSX2's when it starts, and again at the start of a game,
    # where it also looks for the ID in the path of the cache.
    0x83BBD0: (bytes.fromhex("d7030034"), bytes.fromhex("1f2003d5")),
    0x837278: (bytes.fromhex("a0020054"), bytes.fromhex("3f000014")),
    0x83CE74: (bytes.fromhex("2b2b0054"), bytes.fromhex("1d000014")),
}

SCREEN_CHANGES = "orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden|uiMode"
COMPONENTS = f"""
        <provider android:name="{LOADER}.RomMStart" android:authorities="{ROMM_PKG}.start" android:exported="false" android:initOrder="200"/>
        <provider android:name="{KIT}.RomMFilesProvider" android:authorities="{ROMM_PKG}.romm" android:exported="false" android:grantUriPermissions="true" android:initOrder="100"/>
        <activity android:name="{KIT}.ui.RomMSettingsActivity" android:exported="false" android:label="RomM" android:theme="@style/AppTheme.NoActionBar"/>
        <activity android:name="{KIT}.ui.RomMPlayActivity" android:configChanges="{SCREEN_CHANGES}" android:excludeFromRecents="true" android:exported="false" android:theme="@style/AppTheme.NoActionBar"/>
        <activity android:name="{KIT}.ui.RomMSavesActivity" android:configChanges="{SCREEN_CHANGES}" android:excludeFromRecents="true" android:exported="false" android:theme="@android:style/Theme.Translucent.NoTitleBar"/>
"""

XML = '<?xml version="1.0" encoding="utf-8"?>\n'
LEFT_OUT = '<exclude domain="sharedpref" path="romm.xml"/><exclude domain="external" path="RomM"/>'
RESOURCES = {
    "xml/romm_network.xml": XML + """<!-- Servers at home may have a certificate of their own, or none. The player is asked first. -->
<network-security-config>
    <base-config cleartextTrafficPermitted="true">
        <trust-anchors>
            <certificates src="system"/>
            <certificates src="user"/>
        </trust-anchors>
    </base-config>
</network-security-config>
""",
    # The sign-in only works on this device, and the cache can take several gigabytes.
    "xml/romm_backup.xml": XML + f"<full-backup-content>{LEFT_OUT}</full-backup-content>\n",
    "xml/romm_data_extraction.xml": XML
    + f"<data-extraction-rules><cloud-backup>{LEFT_OUT}</cloud-backup>"
    + f"<device-transfer>{LEFT_OUT}</device-transfer></data-extraction-rules>\n",
    "drawable/ic_romm_24.xml": XML + """<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24" android:tint="?attr/colorControlNormal">
    <path android:fillColor="@android:color/white" android:pathData="M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96zM19,18H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h0.71C7.37,7.69 9.48,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3s-1.34,3 -3,3z"/>
</vector>
""",
}
MENU_ITEM = '<item android:icon="@drawable/ic_romm_24" android:id="@+id/action_romm" android:title="RomM" />'


def replace_once(text: str, old: str, new: str, what: str) -> str:
    if text.count(old) != 1:
        raise SystemExit(f"{what} isn't as expected; is this an APK of NetherSX2 4248?")
    return text.replace(old, new)


def patch_text(path: Path, change) -> None:
    path.write_text(change(path.read_text(encoding="utf-8")), encoding="utf-8")


def add_updates(decoded: Path) -> None:
    """What the repository got after the release, and the changes to the native library."""
    for source, target in DATA_FILES.items():
        shutil.copyfile(REPO_ROOT / source, decoded / "assets" / target)
    library = decoded / "lib/arm64-v8a/libemucore.so"
    data = bytearray(library.read_bytes())
    for offset, (old, new) in NATIVE_FIXES.items():
        if data[offset : offset + 4] not in (old, new):
            raise SystemExit("libemucore.so isn't as expected; is this an APK of NetherSX2 4248?")
        data[offset : offset + 4] = new
    library.write_bytes(data)


def add_other_patches(decoded: Path) -> None:
    # It also turns off the check for NetherSX2's ID in the path of the data, which this patch needs.
    patch_root_storage.patch_decoded_dir(decoded)
    if any(decoded.glob(f"smali*/{patch_ra_host.PKG_PATH}/RetroAchievementsIni.smali")):
        patch_ra_host.patch_decoded_dir(decoded)
    else:
        print("patch_ra_host.py skipped: this APK has no RetroAchievementsIni class")


def patch_manifest(text: str) -> str:
    # The manifest's own package stays, because the resources have that name; see patch_apktool_yml.
    text = re.sub(rf'(android:authorities=")({re.escape(PKG)})\.', rf"\g<1>{ROMM_PKG}.", text)
    text = text.replace(f'android:name="{PKG}.action.', f'android:name="{ROMM_PKG}.action.')
    text = text.replace('android:label="NetherSX2"', f'android:label="{APP_NAME}"')
    text = replace_once(
        text,
        'android:appComponentFactory="androidx.core.app.CoreComponentFactory"',
        f'android:appComponentFactory="{LOADER}.RomMComponents" android:networkSecurityConfig="@xml/romm_network"'
        ' android:fullBackupContent="@xml/romm_backup" android:dataExtractionRules="@xml/romm_data_extraction"',
        "The manifest",
    )
    return replace_once(text, "</application>", COMPONENTS + "    </application>", "The manifest")


def patch_apktool_yml(text: str, release: int) -> str:
    text = replace_once(text, "renameManifestPackage: null", f"renameManifestPackage: {ROMM_PKG}", "apktool.yml")
    text = re.sub(r"minSdkVersion: '\d+'", f"minSdkVersion: '{MIN_SDK}'", text)
    text = re.sub(r"versionCode: '(\d+)'", rf"versionCode: '\g<1>{release:02d}'", text)
    return re.sub(r"versionName: (\S+)", rf"versionName: \g<1>-romm.{release}", text)


def patch_main_activity(text: str) -> str:
    method = re.compile(
        r"^\.method [^\n]*\(Landroid/view/View;Lxyz/aethersx2/android/GameListEntry;\)V\n.*?^\.end method", re.M | re.S
    )
    inflate = re.compile(r"^    invoke-virtual \{\w+, \w+, (\w+)\}, L[^;]+;->inflate\(ILandroid/view/Menu;\)V\n", re.M)
    found = [m for m in method.finditer(text) if inflate.search(m[0])]
    if len(found) != 1:
        raise SystemExit("The menu of a game isn't as expected; is this an APK of NetherSX2 4248?")
    call = (
        "\n    invoke-static {p0, \\1, p2}, "
        f"L{LOADER.replace('.', '/')}/RomM;->onGameMenu(Landroid/app/Activity;Landroid/view/Menu;L{PKG.replace('.', '/')}/GameListEntry;)V\n"
    )
    body = inflate.sub(lambda m: m[0] + m.expand(call), found[0][0], count=1)
    return text[: found[0].start()] + body + text[found[0].end() :]


def patch_native_library(text: str) -> str:
    """The emulator calls onVMStarted, which is empty in the app."""
    start = ".method public static onVMStarted()V\n    .locals 0\n"
    call = f"\n    invoke-static {{}}, L{LOADER.replace('.', '/')}/RomM;->onGameRunning()V\n"
    return replace_once(text, start, start + call, "The start of a game")


def patch_decoded_dir(decoded: Path, part: Path, release: int) -> None:
    patch_text(decoded / "AndroidManifest.xml", patch_manifest)
    patch_text(decoded / "apktool.yml", lambda text: patch_apktool_yml(text, release))
    classes = find_smali_root(decoded) / PKG.replace(".", "/")
    patch_text(classes / "MainActivity.smali", patch_main_activity)
    patch_text(classes / "NativeLibrary.smali", patch_native_library)
    settings = '<group android:id="@id/settings">'
    patch_text(
        decoded / "res/menu/menu_main_navigation.xml",
        lambda text: replace_once(text, settings, f"{settings}\n        {MENU_ITEM}", "The app's menu"),
    )
    for name, content in RESOURCES.items():
        path = decoded / "res" / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
    assets = decoded / "assets/romm"
    assets.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(part, assets / "part.apk")


def add_loader(apk: Path, dex: Path) -> None:
    with zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED) as file:
        names = set(file.namelist())
        number = next(n for n in range(2, 100) if f"classes{n}.dex" not in names)
        file.write(dex, f"classes{number}.dex")


def patch_apk(args: argparse.Namespace) -> None:
    for path in (args.input, args.part, args.loader, args.keystore):
        if not path.is_file():
            raise SystemExit(f"{path} not found")
    output = (args.output or args.input.with_name(f"{args.input.stem}-romm.apk")).resolve()
    apktool, apksigner = tool_cmd(args.apktool, "apktool"), tool_cmd(args.apksigner, "apksigner")

    with tempfile.TemporaryDirectory(prefix="nethersx2-romm-") as folder:
        work = Path(folder).resolve()
        decoded, unsigned, aligned = work / "decoded", work / "unsigned.apk", work / "aligned.apk"
        framework = ["--frame-path", str(work / "framework")]
        run(apktool + ["d", "-f", *framework, "-o", str(decoded), str(args.input.resolve())])
        add_updates(decoded)
        add_other_patches(decoded)
        patch_decoded_dir(decoded, args.part, args.release)
        run(apktool + ["b", "--use-aapt2", *framework, "-o", str(unsigned), str(decoded)])
        add_loader(unsigned, args.loader)
        align_apk(unsigned, aligned)
        run(
            apksigner
            + ["sign", "--ks", str(args.keystore), "--ks-pass", f"pass:{args.ks_pass}", "--key-pass", f"pass:{args.key_pass}"]
            + ["--out", str(output), str(aligned)]
        )
        run(apksigner + ["verify", str(output)])
    print(f"patched APK: {output}")


def parse_args() -> argparse.Namespace:
    tools = patch_root_storage.default_tool
    parser = argparse.ArgumentParser(description="Add RomM to a NetherSX2 APK.")
    parser.add_argument("input", type=Path, help="NetherSX2 4248 APK")
    parser.add_argument("-o", "--output", type=Path, help="Output APK path")
    parser.add_argument("--part", type=Path, default=PART_APK, help="APK built by :part:assembleRelease")
    parser.add_argument("--loader", type=Path, default=LOADER_DEX, help="classes.dex built by :loader:dex")
    parser.add_argument("--release", type=int, choices=range(100), default=0, metavar="0-99", help="Goes into the version")
    parser.add_argument("--apktool", default=tools("apktool", "apktool.jar"))
    parser.add_argument("--apksigner", default=tools("apksigner", "apksigner.jar"))
    parser.add_argument("--keystore", type=Path, default=REPO_ROOT / "decomp/lib/android.jks")
    parser.add_argument("--ks-pass", default="android_sign")
    parser.add_argument("--key-pass", default="android_sign_alias")
    return parser.parse_args()


if __name__ == "__main__":
    patch_apk(parse_args())
