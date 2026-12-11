# Data safety form — Write

Play Console asks whether the app collects or shares user data. **Collect** means the app sends data off the phone to you or someone else.

Write does not send anything off the phone. Answer the form as follows.

## Overview

| Question | Answer |
|----------|--------|
| Does your app collect or share any of the required user data types? | **No** |
| Is all user data collected by your app encrypted in transit? | Not asked once you say No above |
| Do you provide a way for users to request that their data is deleted? | Not asked once you say No above |

## Data types (all No)

For every group Play lists, choose **No** / not collected / not shared:

- Location
- Personal info (name, email, and so on)
- Financial info
- Health and fitness
- Messages
- Photos and videos
- Audio files
- Files and docs (not sent off the phone; they stay in the user’s folder)
- Calendar
- Contacts
- App activity
- Web browsing
- App info and performance
- Device or other IDs

## Why this matches the code

Checked in the Android app (`android/`) for 1.9.2:

- **No permissions.** The manifest declares none. No `INTERNET`, no storage, no camera, no location. (The built app also carries one internal AndroidX signature permission, `com.stellartimelock.write.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, that users never see and that grants no data access.)
- No analytics (no Firebase, no Google Analytics), no crash reporting, no ads SDK, no account.
- Files are read and written only through the folder the user picks (Storage Access Framework), or a single file another app hands to Write ("Open with").
- The only on-device settings are which folder was picked and whether the welcome page is hidden.
- **Links:** the app opens https://stellartimelock.com, the privacy policy page and the terms of use page (https://stellartimelock.com/write/terms/) in the user's browser **only when the user taps them**. The app itself makes no network request.
- **Send feedback:** opens the user's mail app with a draft to stellartimelock@gmail.com (app version, phone model, Android version). The user decides whether to send it. Write sends nothing and does not collect this data. Because the user sends it from their own mail app, Play's "collected" definition does not apply.

Android itself may back up app settings if the user has device backup on. Write does not upload documents.

## Privacy policy URL

https://stellartimelock.com/write/privacy/ (source: `docs/privacy-policy.html`)
