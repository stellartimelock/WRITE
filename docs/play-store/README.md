# Write — Google Play pack

Plain answers and artwork for listing Write on Google Play. The app is **free** and has **no ads**.

Start here, then open the other files in this folder as Play Console asks for each item.

## Version for this upload

- App name: **Write**
- Package: `com.stellartimelock.write`
- Version name: **1.4**
- Version code: **5**
- Price: Free
- Category: Productivity
- Contains ads: No

## Files in this folder

| File | What it is |
|------|------------|
| `store-listing.md` | Name, short description, full description |
| `data-safety.md` | Data safety form (nothing collected, nothing shared) |
| `content-rating.md` | Content rating questionnaire |
| `target-audience.md` | Adults / 18+, not for children |
| `play-console-declarations.md` | Other yes/no questions Play will ask |
| `icon-512.png` | Store icon (paper and pencil on white) |
| `feature-graphic-1024x500.png` | Feature graphic for the store page |

Privacy policy (host this on the web and paste the URL into Play Console):

- `docs/privacy-policy.md`
- `docs/privacy-policy.html`

## How to build the Play file (on the PC)

The Play file is an **AAB** (Android App Bundle). Build it on the PC that has the house key.

```bash
export WRITE_KEYSTORE=/path/to/house.keystore
export WRITE_KEY_ALIAS=your-alias
export WRITE_STORE_PASSWORD=...
export WRITE_KEY_PASSWORD=...
cd android
./gradlew bundlePlayRelease
```

The file to upload:

`android/app/build/outputs/bundle/playRelease/app-play-release.aab`

Do not create a new key. Do not put the key path or passwords in git.

## What Isaac still needs to do

1. A Google Play developer account (one-time Google fee).
2. Host `docs/privacy-policy.html` somewhere public and paste that URL into Play Console.
3. Take **at least two phone screenshots** of Write running (list screen and editor) and upload them.
4. Upload `icon-512.png` and `feature-graphic-1024x500.png`.
5. On the PC, set the four `WRITE_*` values and run `./gradlew bundlePlayRelease`.
6. Upload the AAB and copy the answers from the files in this folder.

The feature graphic is a simple stand-in. You can replace it later with a nicer one (still 1024×500).
