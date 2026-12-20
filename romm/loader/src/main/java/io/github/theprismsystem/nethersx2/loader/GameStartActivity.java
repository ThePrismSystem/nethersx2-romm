package io.github.theprismsystem.nethersx2.loader;

import android.app.Activity;
import android.os.Bundle;

/** Stands in for the emulator's screen, and sends the player to the one that gets the game ready. */
public final class GameStartActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startActivity(RomM.preparation(this, getIntent()));
        overridePendingTransition(0, 0);
        finish();
    }
}
