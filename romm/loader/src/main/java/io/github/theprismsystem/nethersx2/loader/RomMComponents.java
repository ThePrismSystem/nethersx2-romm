package io.github.theprismsystem.nethersx2.loader;

import android.app.Activity;
import android.app.AppComponentFactory;
import android.content.ContentProvider;
import android.content.Intent;

/** Creates the app's screens and providers, those of the RomM part among them. */
public final class RomMComponents extends AppComponentFactory {
    private static final String EMULATION = "xyz.aethersx2.android.EmulationActivity";

    /** Every start of a game passes here, whether it comes from the library, a shortcut or another app. */
    @Override
    public Activity instantiateActivity(ClassLoader loader, String name, Intent intent)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (EMULATION.equals(name) && RomM.prepares(intent)) return new GameStartActivity();
        return super.instantiateActivity(RomM.loaderOf(name, loader), name, intent);
    }

    @Override
    public ContentProvider instantiateProvider(ClassLoader loader, String name)
            throws InstantiationException, IllegalAccessException, ClassNotFoundException {
        if (name.startsWith("io.github.theprismsystem.romm.") && !RomM.isLoaded()) return new EmptyProvider();
        return super.instantiateProvider(RomM.loaderOf(name, loader), name);
    }
}
