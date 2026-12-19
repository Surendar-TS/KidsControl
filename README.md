# KidsControl

An Android phone controller and a Google TV child launcher for a single family TV. Both apps run locally on Android 9 or later. The phone only needs to be on the network to change rules, receive requests or use the remote.

## Set up at home

1. Install **KidsControl-tv.apk** on the Lumio Google TV and **KidsControl-phone.apk** on the parent phone. These are personal test builds. Use a trusted file transfer method such as a USB drive and a TV file manager. If prompted, allow installation for that source temporarily. The two APKs have different package names. Developer options and a cloud account are unnecessary.
2. Open KidsControl on the TV. From **Accessibility**, enable **KidsControl**. Read the disclosure first. The service detects app changes and checks the time. It cannot read window contents. On some Android versions, sideloaded apps require **Allow restricted settings** in the app info menu. Some TV firmware may restrict this entirely.
3. On a trusted home Wi-Fi network, enter the TV address shown on screen into the phone app. Compare all four groups of the TV ID and proceed only if they match. Enter the six-digit code on the phone. Pair privately before letting a child use the TV. One parent phone can pair. Use a screen lock on that phone.
4. In **Apps**, choose suitable installed apps. Set up child profiles, content ratings, purchase PINs and autoplay restrictions within those apps. Check the **Schedule** tab. Both weekday and weekend defaults are 60 minutes between 7 am and 8 pm, according to the TV clock.
5. Tap **Start Kids mode**. Verify the green status and try opening both an allowed and a blocked app using the physical remote. If the TV reports protection offline, reopen the TV app and check the Accessibility service before relying on it.
6. Use **Today** to pause, resume, open an allowed app, return to the kids screen or give extra minutes. Extra minutes expire at midnight and cannot extend bedtime. Resume separately after pausing. **End Kids mode** restores ordinary use.
7. For remote keys, open **Remote** and select **Show code on TV**. Enter the separate Google pairing code. Android TV Remote Service must be present, enabled and up to date. Pairing the remote does not grant KidsControl enforcement permissions.

## What to expect

- Viewing time measures a recognized foreground app with the TV interactive in Kids mode. It includes browsing or pausing inside an app. The KidsControl launcher itself takes no minutes. Usage is saved on transitions and about every ten seconds. A crash may lose that interval. Requests for time appear while the phone dashboard is open and clear on grant or dismissal. They are not push notifications.
- This is best-effort supervision. A window change must reach the Accessibility service before the TV can bring KidsControl forward. An app can appear briefly. Android can stop the service, block a background launch, or miss a foreground transition. Settings remain available. Uninstallation, disabling Accessibility, changing the clock, switching users and clearing app data are possible bypasses. Use Google TV profile locks or parental controls as a second layer.
- The app list comes from Android launcher entries. System panels, HDMI devices, casting, picture-in-picture and some built-in sources can bypass limits. The launcher does not inspect videos, ratings, sites or channels. Avoid allowing browsers, settings utilities or unfiltered streaming profiles.
- Power sends the TV's standby toggle. Waking from deep standby requires network support. Channel +/- sends standard TV key events. A live-TV app or tuner must handle them. An external set-top box may require its own remote. No commands run through a debugging shell.
- If the TV address changes, use TV setup to see its new address and update it on the phone. Keep both devices on the same private IPv4 network without client isolation. The TV listens on TCP 38461 and the optional Google remote uses TCP 6466/6467. Keep these ports private.
- The TV and phone use Android Keystore identities. KidsControl pins the full TV certificate after manual ID comparison and checks a random phone token on each TLS request. The TV displays a code only while unpaired. It changes after five minutes or five wrong attempts. The phone stores credentials in app-private preferences with backup disabled. No analytics or cloud relay is used.
- To replace the phone use **TV settings → Disconnect phone** in the parent app. In case of phone loss, clear KidsControl data on the TV and configure it again. Revoke any separate Google remote pairing through the TV settings as well.

## Development

Linux x86-64, JDK 17 or 21, Android SDK Platform 35, Build Tools 35.0.0, zip and unzip. Set ANDROID_HOME to your SDK. In this cloud workspace, `./setup-linux.sh` can provision just the required Google archives with checksum verification into /workspace/android. Use Android tools according to their SDK licenses.

```sh
./build.sh
./test.sh
```

The shell build runs aapt2, javac, D8, zipalign and apksigner directly. It creates both APKs and an ignored local debug signing key in build/. Keep the key private and stable to install updates without uninstalling. Use a protected release signing process before distribution. The Android components are in src/family/kidscontrol, with package manifests in phone/ and tv/. The interface uses packaged WebView assets, a local Android bridge and no network-loaded pages. Outfit is bundled under its OFL license.

The JVM tests check time accounting and remote protocol frames. The UI suite needs Python 3, Playwright and /usr/bin/chromium. It serves the assets on loopback and simulates the Android bridge. Screenshots in build/ use test data. Run the following checks on real hardware before relying on enforcement.

- Start Kids mode with a one-minute test limit. Try an unapproved app from Google TV Home, then play an approved one. Verify return at expiry even with the phone disconnected.
- Request extra time on TV and grant five minutes on the phone. Set bedtime one minute ahead and confirm it still ends viewing. Restore the desired schedule.
- Reboot the TV, verify the guard reconnects, check remaining minutes, and try power, volume, navigation and channel keys with the actual sources.
