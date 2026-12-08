# Write — Google Play pack

Plain answers and artwork for listing Write on Google Play. The app is **free and open source** (MIT, https://github.com/stellartimelock/WRITE) and has **no ads**.

Start here, then open the other files in this folder as Play Console asks for each item.

## Version for this upload

- App name: **Write**
- Package: `com.stellartimelock.write`
- Version name: **1.9.1**
- Version code: **11**
- Price: Free (open source, MIT)
- Contact: stellartimelock@gmail.com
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

- Live: https://stellartimelock.com/write/privacy/
- `docs/privacy-policy.md`
- `docs/privacy-policy.html`

## How to build the Play file (on the PC)

The Play file is an **AAB** (Android App Bundle). Build it on a machine that has your release key.

```bash
export WRITE_KEYSTORE=/path/to/your-release.keystore
export WRITE_KEY_ALIAS=your-alias
export WRITE_STORE_PASSWORD=...
export WRITE_KEY_PASSWORD=...
cd android
./gradlew bundlePlayRelease
```

The file to upload:

`android/app/build/outputs/bundle/playRelease/app-play-release.aab`

Use a Play upload key (not an Android debug key; Play rejects those). Do not put the key path or passwords in git.

## What the owner still needs to do

1. A Google Play developer account (one-time Google fee).
2. Paste https://stellartimelock.com/write/privacy/ into Play Console (the page is live).
3. Take **at least two phone screenshots** of Write running (list screen and editor) and upload them.
4. Upload `icon-512.png` and `feature-graphic-1024x500.png`.
5. Set the four `WRITE_*` values to a Play-accepted release key and run `./gradlew bundlePlayRelease`.
6. Upload the AAB and copy the answers from the files in this folder.

The feature graphic is a simple stand-in. You can replace it later with a nicer one (still 1024×500).
