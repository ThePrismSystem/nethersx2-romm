# Created by the loader, by name.
-keep class io.github.theprismsystem.nethersx2.romm.Part { *; }

# In NetherSX2, where the part finds them under these names.
-dontwarn xyz.aethersx2.android.**
-dontwarn io.github.theprismsystem.nethersx2.loader.**
-keepnames class xyz.aethersx2.android.** { *; }
-keepnames class io.github.theprismsystem.nethersx2.loader.** { *; }
