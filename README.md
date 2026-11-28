# ChildLocker

Android-only touch lock for video calls. ChildLocker draws a transparent fullscreen overlay that swallows touch events, so the call stays visible but buttons such as mute and camera cannot be tapped. A small lock icon in the bottom-left corner must be swiped right to unlock.

Home, Recents and Menu are disabled by Samsung's **Recents → app icon → Lock app** screen pinning. A third-party app cannot start that pinning automatically.

## Build

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Use on Samsung

1. Open ChildLocker. Grant **Display over other apps** and **Notifications** when asked.
2. Add the **Touch lock** Quick Settings tile from the notification drawer tile editor.
3. Open the video app and start the call.
4. Open **Recents**, tap the video app icon, and choose **Lock app**.
5. Pull down the notification drawer and tap the **Touch lock** tile. The drawer closes, the current app stays open, and touches are blocked immediately; long-press the tile to open ChildLocker. Samsung screen pinning blocks Home, Recents and Menu.
6. To exit, swipe the small lock icon to the right, then unpin the app with your device PIN/biometric. The notification **Unlock** action also works.

## Limits

- Android 8+ only. iOS cannot do this from a third-party app.
- Navigation blocking depends on Samsung screen pinning; ChildLocker cannot enable it itself.
- Other Android brands need their equivalent app-pinning feature or device-owner lock task.
- Power button, notification shade and system dialogs are not controlled by ChildLocker.
- Overlay permission is manually granted and may be revoked in system settings.
- App is sideloaded; Play Store publication requires justification for overlay use.
