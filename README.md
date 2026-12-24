# BillNexa — Offline billing studio v3.5.2

Package: `in.pixelfire.billnexa`. Android 16 target (API 36), minimum API 23. JDK 17, Gradle 8.11.1, Android Gradle Plugin 8.10.1. No account required. Every included feature is free and unlimited; no subscription, in-app purchase or ad-viewing requirement. Optional Google AdMob browsing-screen banner and native advertising uses internet access; core billing works offline. Native PDF/JPG output, offline catalogue, invoices and backups.

## Build
GitHub Actions → Build BillNexa APK. Pushes build a debug APK for device tests and an unsigned release AAB for compilation verification. Do NOT upload the unsigned AAB or debug APK to Play Console.
For Play upload, generate a dedicated upload keystore locally, protect its backup, and add these repository Actions secrets:
- BILLNEXA_KEYSTORE_BASE64 (base64 of the upload keystore)
- BILLNEXA_STORE_PASSWORD
- BILLNEXA_KEY_ALIAS
- BILLNEXA_KEY_PASSWORD

Never commit passwords or keystore files. Run the workflow manually with signed_release enabled. Download BillNexa-signed-Play-AAB. Keep the same upload key for future versions and enroll in Play App Signing. Android Studio can also generate a signed release bundle locally.

## Privacy
Privacy policy is included in the app (More → Privacy policy) and in docs/privacy.html. Terms and support pages are in docs/terms.html and docs/support.html. Enable GitHub Pages for main /docs (or host the document on your own domain). Verify the public non-PDF URL opens without login before using it in Play Console. Confirm the listed support email is active.

## Before production
See PLAY-STORE.md. Test real devices and the Play internal/closed track. Verify GST requirements independently. The app does not process payments or integrate with GST/e-invoicing services.

Development by Ravi Vadhiya

## Business Suite
Inventory is opt-in per product. Catalogue-linked invoices adjust tracked quantities; edits and deletion reverse recorded stock moves. Existing invoices are not deducted retroactively. Quotations are excluded from sales and inventory. Reports use invoice dates and cumulative received amounts, not cash-flow dates. Customer ledger groups by invoice contact name, phone and GSTIN.

## Handwritten signatures
Save an optional reusable handwritten signature under Settings; apply explicitly to a saved bill. Per-bill strokes are included in native PDF/JPG/print and backups. Editing, duplication or recording payment does not silently reuse the old signature. No DSC or cryptographic PDF signing.

## Shop branding
Enter a shop name in the bill editor or use a saved business profile. Optional JPG/PNG/WebP logo is resized locally and copied to each saved bill. Normal non-GST bills omit the invoice title; GST and quotation document labels remain. Older bills are not silently modified.

## Native Android architecture
All user-facing screens use Android Java Views. NativeStore uses AtomicFile, validates backups and performs stock transactions on a copy before committing. Existing HTML is retained only as an archived reference; a hidden one-time WebView migration reads the previous localStorage origin on first launch. If migration fails, recovery allows retry or explicit backup restore. Native PDF/JPG/print engine and file provider are retained. This is not a cloud database; exports remain local. Device migration and full feature QA are required before release.

## Alternative Android store release (v3.1)
The signed_release workflow also creates a signature-verified APK and SHA-256 checksum. Use BillNexa-signed-distribution-APK for non-Play distribution. Keep the same app-signing key across direct APK updates; a Play upload key is not necessarily the actual installed app's signing key. See ALTERNATIVE-STORES.md. Version 3.5.0 replaces Start.io with Google AdMob (banner and native). Existing provider opt-in is not carried over; Google UMP checks consent before requests. Debug builds use Google's demo ad units; release builds use BillNexa's live IDs. No ads in Bill Ready. Verify merged manifest, store eligibility, privacy messages, consent and delivery before publishing.

## v3.4.1 Template Studio and Bill Ready
30 free named designs combine five header/table layout families and distinct palettes. New bills use a configurable default, saved bills persist individual template IDs; changing appearance does not alter stock, totals or signatures. PDF, JPG and print share the same renderer. Template sample and actual document first-page PDF previews use local PdfRenderer. The Bill Ready popup follows a successful save and offers PDF/JPG, share, print, template and navigation actions. Existing native AlertDialogs share a rounded navy/gold theme; the ready popup is ad-free as of 3.5.0. Device QA pending.

Version 3.4.1 updates the existing shared launcher/header logo to the selected rupee-and-dollar BillNexa design (192 px optimized WebP). Store listing retains the matching 512 px image. No billing or signing-key changes in that version.


## v3.5.0 Xiaomi GetApps / AdMob
Package and signing setup remain unchanged. Build debug for test ads; manually run the signed_release workflow for distribution. Publish the signed APK through Xiaomi GetApps, then link the publicly available listing in AdMob with package in.pixelfire.billnexa. Create the required consent messages under AdMob Privacy & messaging before release. Verify app readiness; live ads are not guaranteed until approval. Review SDK privacy disclosures and test offline mode, opt-out, consent UI, and both ad formats on physical devices.


## v3.5.1 OPPO App Market
Stable native edition with optional AdMob ads. Ad consent and lifecycle cleanup revised. Use the existing signing key and the verified signed distribution APK. Link the public OPPO listing in AdMob, configure applicable Privacy & messaging forms, and check app readiness. Do not upload debug or unsigned artifacts. Test signed upgrades and local data preservation on a physical device; this stable branch does not incorporate the separate v4 cloud-backup branch.


## v3.5.2 fullscreen ads
Existing banner/native placements remain. Interstitials: explicit return to Home from browsing only, at least three eligible returns, three minutes after session start, five minutes since last fullscreen ad and maximum three interstitials per activity session; unavailable ads never delay navigation. Rewarded: Settings > Watch 1 ad · 30 min ad break, explicitly tap when loaded, completion grants 30 minutes without automatic ads. No feature requires an ad. Both formats respect UMP and optional advertising preferences; debug test IDs, live IDs in release. Test dismiss, failed load, opt-out, reward, background and navigation on a physical device.
