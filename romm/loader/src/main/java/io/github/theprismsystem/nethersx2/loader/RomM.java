package io.github.theprismsystem.nethersx2.loader;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.loader.ResourcesLoader;
import android.content.res.loader.ResourcesProvider;
import android.os.ParcelFileDescriptor;
import android.util.Log;
import android.view.Menu;
import dalvik.system.DelegateLastClassLoader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import xyz.aethersx2.android.GameListEntry;

/**
 * Loads the RomM part, an APK in this app's assets. It has its own class loader and its own range of
 * resource IDs, because the app's copies of AndroidX and Material have shortened names and lack what
 * the app doesn't use.
 */
public final class RomM {
    private static final String TAG = "RomM";
    private static final String ASSET = "romm/part.apk";
    private static final String PART = "io.github.theprismsystem.nethersx2.romm.Part";
    private static final String READY = "romm.ready";

    private static RomMPart part;
    private static ClassLoader partLoader;

    private RomM() {}

    /** Without the part, the app works as it does without this patch. */
    static void start(Application app) {
        try {
            File apk = unpack(app);
            ResourcesLoader resources = new ResourcesLoader();
            try (ParcelFileDescriptor file = ParcelFileDescriptor.open(apk, ParcelFileDescriptor.MODE_READ_ONLY)) {
                resources.addProvider(ResourcesProvider.loadFromApk(file));
            }
            // Finds the part's own classes before the app's. It has to be one of Android's loaders, with
            // only such parents: Android checks classes in the background, where it can't ask others, and
            // then rejects a class for good if one that it refers to isn't loaded yet.
            ClassLoader loader = new DelegateLastClassLoader(
                    apk.getPath(), apk.getPath() + "!/lib/arm64-v8a", RomM.class.getClassLoader());
            RomMPart loaded = (RomMPart) loader.loadClass(PART).getDeclaredConstructor().newInstance();
            loaded.start(app, resources);
            partLoader = loader;
            part = loaded;
        } catch (IOException | ReflectiveOperationException | PackageManager.NameNotFoundException | LinkageError e) {
            Log.e(TAG, "Loading the RomM part failed", e);
        }
    }

    /** Copies the part out of the app, once after every installation. */
    private static File unpack(Context app) throws IOException, PackageManager.NameNotFoundException {
        long installed = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).lastUpdateTime;
        File folder = new File(app.getCodeCacheDir(), "romm");
        File apk = new File(folder, installed + ".apk");
        if (apk.isFile()) return apk;

        File[] old = folder.listFiles();
        if (old != null) for (File file : old) file.delete();
        folder.mkdirs();
        File unfinished = new File(folder, "unfinished");
        try (InputStream asset = app.getAssets().open(ASSET)) {
            Files.copy(asset, unfinished.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        unfinished.setReadOnly(); // Android 14 requires it of code
        if (!unfinished.renameTo(apk)) throw new IOException("Can't rename " + unfinished);
        return apk;
    }

    static ClassLoader loaderOf(String className, ClassLoader app) {
        return partLoader != null && className.startsWith("io.github.theprismsystem.romm.") ? partLoader : app;
    }

    static boolean isLoaded() {
        return part != null;
    }

    static boolean prepares(Intent game) {
        return part != null && !game.getBooleanExtra(READY, false) && part.prepares(game);
    }

    static Intent preparation(Context context, Intent game) {
        return part.preparation(context, game);
    }

    /** Marks an intent of the emulator's screen as prepared. */
    public static Intent ready(Intent game) {
        return game.putExtra(READY, true);
    }

    /** Called by MainActivity, see patches/patch_romm.py. */
    public static void onGameMenu(Activity activity, Menu menu, GameListEntry game) {
        if (part != null) part.onGameMenu(activity, menu, game);
    }

    /** Called by NativeLibrary on the emulator's thread. */
    public static void onGameRunning() {
        if (part != null) part.onGameRunning();
    }
}
