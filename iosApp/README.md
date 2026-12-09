# just.track for iPhone

The iPhone app shares the database and money logic with Android through the
`shared` Kotlin module, and draws its own screens in SwiftUI.

## Open in Xcode (on a Mac)

```sh
brew install xcodegen
cd iosApp
xcodegen generate
open JustTrack.xcodeproj
```

Pick an iPhone simulator and press Run. The first build also compiles the
shared Kotlin code, so it takes a few minutes; later builds are quick.

## Without a Mac

Every push that touches `shared/` or `iosApp/` builds the app on GitHub's
Macs (see `.github/workflows/ios.yml`). A green run means it compiles for
iPhone.

## Still to do

- Port the remaining logic in `shared/src/androidMain` to `commonMain`
  (it still uses Java dates and numbers).
- Home-screen widgets and a Live Activity for the Dynamic Island. Both need
  an Apple developer team and an App Group so they can read the database.
- Signing and TestFlight upload, once there is an Apple Developer account.
