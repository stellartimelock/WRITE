# Play Console declarations — Write

Other questions Play usually asks. If a screen is not listed, the safe default for Write is **No** / **Not applicable**, because the app has no account, no ads, no internet, and no special device access. Write is free and open source (MIT).

## App access / login

| Question | Answer |
|----------|--------|
| All functionality available without special access? | **Yes** (no login) |
| Restricted access (login needed to test)? | **No** |

## Ads

| Question | Answer |
|----------|--------|
| Does this app contain ads? | **No** |

## In-app products / payments

| Question | Answer |
|----------|--------|
| In-app products | **No** |
| Uses Google Play Billing | **No** (nothing to buy) |

## News / COVID / government / finance / health

| Question | Answer |
|----------|--------|
| News app | **No** |
| COVID-19 related | **No** |
| Government app | **No** |
| Financial features (banking, wallets, trading) | **No** |
| Health features | **No** |

Write never stores a wallet seed or private key.

## Account deletion

| Question | Answer |
|----------|--------|
| Users can create an account | **No** |
| Account deletion | **Not applicable** — there is no account |

## Data safety

See `data-safety.md`. Summary: **no data collected, no data shared**.

## Permissions

The app declares **no user-facing permissions** (no storage, internet, camera, location, or similar).

The built app also contains one AndroidX **signature** permission that users never see: `com.stellartimelock.write.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. That is an internal library guard, not something Play treats as storage or internet access.

It uses the system folder picker. The user chooses one folder. That is not a Play “storage permission” declaration. It opens external links (stellartimelock.com, the privacy page) in the browser only when tapped, and the Send feedback button opens the mail app; neither needs a permission.

Do **not** add:

- `MANAGE_EXTERNAL_STORAGE` (all-files access)
- `READ_EXTERNAL_STORAGE` / `WRITE_EXTERNAL_STORAGE`
- `requestLegacyExternalStorage`

## Sensitive permissions (all No)

| Permission / API | Answer |
|------------------|--------|
| All files access (`MANAGE_EXTERNAL_STORAGE`) | **No** |
| Photos / videos / music (photo picker or media) | **No** |
| SMS / call log | **No** |
| Location | **No** |
| Camera / microphone | **No** |
| Contacts | **No** |
| Accessibility | **No** |
| Notification listener | **No** |
| Query all packages | **No** |
| Exact alarms | **No** |
| Full-screen intent | **No** |
| Foreground service | **No** |
| Background location | **No** |

## Store presence

| Question | Answer |
|----------|--------|
| Free or paid | **Free** (open source, MIT) |
| Contains ads | **No** |
| Category | **Productivity** |

## Children

See `target-audience.md`. Not designed for children. Target 18+.

## Privacy policy

Required. Live at https://stellartimelock.com/write/privacy/ (source: `docs/privacy-policy.html`). Paste that URL.

## Contact

Email: stellartimelock@gmail.com

Source code (public, MIT): https://github.com/stellartimelock/WRITE
