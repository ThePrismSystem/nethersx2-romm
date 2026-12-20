package io.github.theprismsystem.nethersx2.loader;

import android.app.Application;

/** Starts RomM: Android creates an app's providers before anything else of it. */
public final class RomMStart extends EmptyProvider {
    @Override
    public boolean onCreate() {
        RomM.start((Application) getContext().getApplicationContext());
        return true;
    }
}
