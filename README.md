# BillNexa — Offline billing studio v3.4.1

Package: `in.pixelfire.billnexa`. Android 16 target (API 36), minimum API 23. JDK 17, Gradle 8.11.1, Android Gradle Plugin 8.10.1. No account required. Optional Start.io 5.5.2 browsing-screen banner advertising uses internet access; core billing works offline. Native PDF/JPG output, offline catalogue, invoices and backups.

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
The signed_release workflow also creates a signature-verified APK and SHA-256 checksum. Use BillNexa-signed-distribution-APK for non-Play distribution. Keep the same app-signing key across direct APK updates; a Play upload key is not necessarily the actual installed app's signing key. See ALTERNATIVE-STORES.md. Version 3.4.1 integrates Start.io app ID 211789405, one banner per eligible browsing screen and opt-in preferences. Debug builds request test ads; release builds request live ads. Verify merged manifest, SDK behavior, consent, store eligibility and ad delivery before publishing.

## v3.4.1 Template Studio and Bill Ready
30 free named designs combine five header/table layout families and distinct palettes. New bills use a configurable default, saved bills persist individual template IDs; changing appearance does not alter stock, totals or signatures. PDF, JPG and print share the same renderer. Template sample and actual document first-page PDF previews use local PdfRenderer. The Bill Ready popup follows a successful save and offers PDF/JPG, share, print, template and navigation actions. Existing native AlertDialogs share a rounded navy/gold theme; the ready popup has a separate optional banner below actions. Device QA pending.

Version 3.4.1 updates the existing shared launcher/header logo to the selected rupee-and-dollar BillNexa design (192 px optimized WebP). Store listing retains the matching 512 px image. No billing, ad or signing-key changes.


## Current v4.0.24 free release
Based on the full v4.0.23 application including Supabase login/signup, OTP and recovery, existing encrypted session, Google Drive Studio, backup/restore, currencies, templates and print. All billing and Drive features are unlimited without payments. Start.io and the Android subscription/PayPal client have been removed. AdMob banner, native, interstitial and opt-in rewarded ads use UMP, fresh opt-in, frequency limits and debug test IDs. Older payment-server sources are retained for historical audit and are not invoked by this Android app; any actual external legacy recurring payment arrangements must be managed separately. Test sign-in, signup, OTP, Drive OAuth and signed upgrade on a real phone before publishing.


## v4.0.25 direct ads
No app-specific enable prompt. Advertising is enabled by default for users without a saved advertising choice; UMP manages required consent before any ad request. Existing explicit local opt-outs are retained, and More > Advertising privacy contains a direct privacy link and pause/resume control. Rewarded remains opt-in. All v4 features and signing settings remain unchanged.
