# Installing just.track on your iPhone (SideStore)

Takes about 15 minutes once. You need a computer (Windows or Mac) only for this first setup, plus a USB cable for your iPhone.
After that, everything happens on the phone. Use your own Apple ID; it's safe, and nobody else sees it.

## On the iPhone first

1. From the App Store, install **LocalDevVPN** (free). SideStore uses it to refresh apps without a computer.
2. Save the **just-track.ipa** file you were sent into the **Files** app (On My iPhone, or iCloud Drive).

## On the computer (one time)

3. **Windows only:** install **iTunes** from apple.com (not the Microsoft Store version) and **iCloud**, so the PC can talk to the iPhone.
4. Download **iloader** from the SideStore website: **sidestore.io** → Get started / Install. Pick Windows or Mac.
5. Plug the iPhone in with the cable. Unlock it, and tap **Trust** when it asks, then enter your passcode.
6. Open iloader, sign in with **your Apple ID**, pick your iPhone and choose **Install SideStore**. Wait until it says it's done.

You can unplug now. You won't need the computer again.

## Back on the iPhone

7. Turn on **Developer Mode**: Settings → Privacy & Security → Developer Mode → on. The phone restarts; confirm **Turn On** after it does.
8. Trust the app: Settings → General → **VPN & Device Management** → tap your Apple ID → **Trust**.
9. Open **LocalDevVPN** and tap **Connect**.
10. Open **SideStore**, sign in with the same Apple ID.
11. In SideStore go to **My Apps**, tap **+**, and pick **just-track.ipa** from Files. When it finishes, just.track is on your Home Screen.

## Every few days (important)

Apps installed this way stop opening after **7 days** unless refreshed.

- Open **LocalDevVPN** → Connect, then open **SideStore** → My Apps → **Refresh All**. That's it, anywhere with internet.
- Do it every 3–5 days to be safe. If you forget and the app won't open, just refresh: **your data is still there**.

## Updating to a new version

When you're sent a new **just-track.ipa**, open SideStore → My Apps → **+** and pick the new file. It updates in place and keeps your data.

## If something goes wrong

- "Could not find device" in iloader: re-plug the cable, unlock the phone, tap Trust again; on Windows make sure iTunes is installed.
- Refresh fails: make sure LocalDevVPN shows Connected, then try again.
- These tools change their screens now and then; the current guide is at **docs.sidestore.io**.
