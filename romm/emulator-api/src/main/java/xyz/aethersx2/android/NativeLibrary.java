package xyz.aethersx2.android;

import android.content.Context;
import java.nio.file.Path;

public class NativeLibrary {
    /** Starts the emulator's library if it isn't running yet, and reads its game list. */
    public static boolean initializeOnce(Context context, boolean refreshGameList) {
        throw new UnsupportedOperationException();
    }

    /** Null until {@link #initializeOnce}. */
    public static String getDataDirectory() {
        throw new UnsupportedOperationException();
    }

    public static GameListEntry[] getGameListEntries() {
        throw new UnsupportedOperationException();
    }

    public static String getMemoryCardPath(String name) {
        throw new UnsupportedOperationException();
    }

    public static String getGameSettingsPath(int crc) {
        throw new UnsupportedOperationException();
    }

    public static Path getSaveStatePath(String serial, int crc, int slot) {
        throw new UnsupportedOperationException();
    }

    public static String getStringSettingValue(String section, String key, String defaultValue) {
        throw new UnsupportedOperationException();
    }
}
