package io.github.theprismsystem.nethersx2.loader;

import android.app.Application;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.loader.ResourcesLoader;
import android.view.Menu;
import xyz.aethersx2.android.GameListEntry;

/** What NetherSX2 calls in the RomM part, on the main thread unless it says otherwise. */
public interface RomMPart {
    /** Called before the emulator itself starts. */
    void start(Application app, ResourcesLoader resources);

    /** Whether the game that this intent starts needs {@link #preparation} first. */
    boolean prepares(Intent game);

    /** The screen that gets the game ready and then starts it with {@link RomM#ready}. */
    Intent preparation(Context context, Intent game);

    /** A game's menu in the library is about to open. */
    void onGameMenu(Activity activity, Menu menu, GameListEntry game);

    /** The PS2 has started. Called on the emulator's thread. */
    void onGameRunning();
}
