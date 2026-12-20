# This fork: NetherSX2 RomM

This fork adds a patch that connects NetherSX2 to [RomM](https://github.com/rommapp/romm). Sign in to your RomM server with "RomM" in NetherSX2's menu, and the PS2 games in your RomM library show up beside the ones in your game folders. A game streams through [RomM-On-Demand](https://github.com/ThePrismSystem/RomM-On-Demand) while you play, so it starts before all of it has arrived.

- It plays `.iso`, `.chd`, `.cso`, `.zso`, `.bin`, `.img`, `.mdf` and `.nrg` images. Zipped games in RomM don't show up.
- What was downloaded stays in a cache, and the next start uses that.
- A game that is both on the device and in RomM shows once, as the local copy.
- Memory cards and save states sync with RomM, for games on the device too. NetherSX2 keeps all games on one memory card, so a game that is in RomM gets its own when you first start it. That card begins as a copy of the shared one, which keeps the saves you already have. RomM's save comes down before the game starts and the device's save goes up when you quit. When RomM has a save this device hasn't seen, you pick which one to play with; "RomM saves" in a game's menu opens the same choice at any time.
- "Show RomM Streaming Stats" in the RomM settings shows the download speed and how much of the game is cached.

NetherSX2 isn't open source, so there is no APK to download here. This builds one from NetherSX2's release 2.2n, which it downloads:

```sh
git clone --recurse-submodules https://github.com/ThePrismSystem/nethersx2-romm
cd nethersx2-romm
ANDROID_HOME=<your Android SDK> romm/build-apk.sh
```

The result installs beside NetherSX2 as its own app (`io.github.theprismsystem.nethersx2romm`) and needs Android 11. It also has what this repository added after that release: the current GameDB, cheats and controllers, the fix for Scarface's RetroAchievements, and the folder on the device's storage from `patch_root_storage.py`. NetherSX2 refuses to run under another app ID, so the patch turns that check off in its native library. `patch_ra_host.py` is left out because it needs classes that 2.2n doesn't have. Please don't report problems with this fork to NetherSX2.

<p align="center">
  <img width="312" height="312" src="/.github/assets/logo_light.png">
</p>

# NetherSX2-patch
This is a continuation of NetherSX2 to build on the amazing work already done by Anon and EZOnTheEyes

They aim to do the following:
* Remove the unnecessary ad services bloat left in the apk
* Fix the RetroAchievements Notifications
* Expose more Global settings in the App Settings to the user
* Update the GameDB, Controller Support, and the Widescreen and No-Interlace Patches
* Add additional AetherSX2/NetherSX2 spesific fixes to the GameDB
* Resign the APK to Remove the Play Protect Warning

## Installing NetherSX2
Once you've grabbed a copy of the [NetherSX2 APK](https://github.com/Trixarian/NetherSX2-patch/releases/download/2.1/NetherSX2-v2.1-4248.apk), it's time to install it on to your device

If you were using a copy of NetherSX2 1.9a or above: 
1. (Optional) Backup your files in case something goes wrong. The easiest method is to use the AetherSX2's built in Transfer Data function by using it's Export feature to move your files to an external folder. This will backup your bios files, memcards, save states, game settings, covers and texture packs
2. Install the apk normally to update to the latest version and keep your current settings

If you were using AetherSX2 or a copy of NetherSX2 older than 1.9a:
1. Backup your files. The easiest method is to use the AetherSX2's built in Transfer Data function by using it's Export feature to move your files to an external folder. This will backup your bios files, memcards, save states, game settings, covers and texture packs
2. After backing up your files, you need to remove any previous copies of AetherSX2 or NetherSX2. Do this by Uninstalling the app normally. Be sure NOT to keep any files if prompted
3. With the Backup and Uninstalls done, all that remains is to navigate to where you put your NetherSX2 apk with your File Manager (named Files or File Manager depending on your device) and tapping it to install it to your device
4. Once installed, run the app and configure it normally. Once at the Game List screen, you can access the Transfer Data/Backup Data feature and Import the files you exported earlier by navigating to the folder you put all your backed up files. This should import your bios files, memcards, save states, game settings, covers and texture packs
5. Now spend some time redoing the Global App Settings and you should be ready to go

## Frequently Asked Questions
### Why use NetherSX2 over AetherSX2?
Use NetherSX2 if you want:
* RetroArchievements
* Online Gaming Support
* Up to date configuration files
* No Ads (for AetherSX2 3036/4248 users)
* NetherSX2 specific bug fixes for games
* Better controller support for automatic setup
* Have more control over your emulator via settings

### Which variant should I be using between Classic (3668) and Patched (4248)?
This largely depends on the games you will be playing. Generally Classic will be more performant - and some games will only function well on it like the Nascar ones - but it will be lacking some graphical and bug fixes only present in 4248. It's recommended to use 3668 with Mali or less powerful devices to get the best performance. For more powerful or Adreno devices, 4248 is the recommended variant to use

### What are the best settings for performance?
The default Optimal/Safe settings are the most compatible and performant for most games. You can further optimize them by using the Vulkan GPU renderer and setting Hardware Download Mode to Disable Readbacks. With 3668, also make sure to enable Threaded Presentation when using the Vulkan GPU renderer

## Downloads
### Stable
* [NetherSX2-v2.1-4248.apk](https://github.com/Trixarian/NetherSX2-patch/releases/download/2.1/NetherSX2-v2.1-4248.apk)

### Development Build
* [NetherSX2-v2.2n-4248.apk](https://github.com/Trixarian/NetherSX2-patch/releases/download/2.2n/NetherSX2-v2.2n-4248.apk)

## Credits
* PCSX2: <https://github.com/PCSX2/pcsx2> 
* EZOnTheEyes: <https://www.youtube.com/@EZOnTheEyes>
* Saramagrean: <https://github.com/Saramagrean/NetherSX2-cheats>
* Android Keystore: <https://github.com/jorfao/pkStore>
* SDL_GameControllerDB: <https://github.com/mdqinc/SDL_GameControllerDB>
