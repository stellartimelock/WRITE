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

Checked in the Android app (`android/`):

- No `INTERNET` permission
- No analytics (no Firebase, no Google Analytics)
- No crash reporting
- No ads SDK
- No account
- Files are read and written only through the folder the user picks (Storage Access Framework)
- The only on-device setting is which folder was picked

Android itself may back up app settings if the user has device backup on. Write does not upload documents.

## Privacy policy URL

Host `docs/privacy-policy.html` and paste that public URL here in Play Console.
