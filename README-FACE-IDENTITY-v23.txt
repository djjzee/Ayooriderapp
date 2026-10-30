AYOO Rider secure face identity v23 - ANDROID SOURCE PATCH
Date: 2026-10-14

Copy the included app folder into the AYOO Rider Android Studio project and overwrite the two files, then run/install from Android Studio.

What changed:
- Captures three consistent front-facing samples for the real identity template.
- Uses left/right/up/down only for liveness, not as the identity average.
- Rejects blank, gray, badly mapped, too dark, too bright, or low-detail face crops.
- Rejects a face change between the initial identity scan and the movement steps.
- Sends identity template version 3 so old weak registrations cannot be reused.

No APK is included.
