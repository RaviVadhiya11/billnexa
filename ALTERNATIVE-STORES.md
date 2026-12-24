# BillNexa 3.5.2 — Alternative store release

Package: in.pixelfire.billnexa; version code 22; min Android 6; target Android 16.

## Build and publish
1. Create or reuse the correct **app-signing** keystore locally. Keep encrypted backups; do not commit credentials. Preserve the signing key of any previous public APK.
2. Configure BILLNEXA_KEYSTORE_BASE64, BILLNEXA_STORE_PASSWORD, BILLNEXA_KEY_ALIAS and BILLNEXA_KEY_PASSWORD in Actions secrets. Run Build BillNexa APK manually with signed_release=true.
3. Download BillNexa-signed-distribution-APK. Verify its signature, certificate and SHA-256 checksum. Install on a real phone and test an update from the previous signed version without losing records.
4. OPPO App Market: use the OPPO developer portal and submit the verified signed APK. Xiaomi GetApps: https://global.developer.mi.com/ . PhonePe Appstore developer portal: https://developer.phonepeappstore.com/ . Samsung Galaxy Store Seller Portal: https://seller.samsungapps.com/ . Create developer accounts, complete current verification and submit the signed APK, real screenshots, icon, public privacy URL, support details and store declarations. Approval is not guaranteed.

## Store listing draft
Title: BillNexa – Bill & Invoice Maker
Short description: Create bills, GST invoices and quotations; manage stock and payments offline.
Full description: BillNexa is a native Android billing workspace for retailers, freelancers and small businesses. Create and share PDF or JPG bills, organize customers and products, track outstanding payments, manage optional inventory and export local backups. Tax compliance must be checked independently. All included features are free and unlimited, with optional advertisements and no subscriptions or in-app purchases. No payments are processed by the app.

## Ads phase (integrated; verification pending)
Google AdMob replaces Start.io. Banner and Native Advanced ads use a fresh opt-in, Google UMP privacy checks, demo IDs in debug and BillNexa live IDs in release. Publish required consent messages in AdMob Privacy & messaging, publish the signed APK on OPPO App Market (or another supported store) and link its public listing using the unchanged package name. Check review and payment status; no live ads are guaranteed. Test consent, opt-out, no-fill, offline use, lifecycle and the merged manifest. Never click live ads for testing.

## Release QA (pending)
- Clean installation and signed upgrade; offline launch and migration; backup and restore.
- Standard/GST bills, quotation conversion, duplicate numbering, discount and tax totals.
- Inventory edit/delete reversal; payment ledger and dashboard totals.
- History sorting and filters; small screens, large text, keyboard and navigation.
- Handwritten and imported signatures, PDF/JPG, multi-page print and sharing.
- Check public policy pages and store forms against the exact shipped APK.

## v3.5.0 advertising placement QA
- One inline banner at the end of eligible browsing screens: Home, Bills, Customers, Product Bill Studio, Inventory, Reports, Quotations and Ledger; one labeled native ad on Items instead of a banner. No editor, Bill Ready, preview, signature, payment dialog, export, settings or privacy page placement.
- Test navigation, scroll, rotation, keyboard and offline use; failed banner requests collapse the slot. More > Advertising & privacy shows the last callback status for the session. A live banner is not guaranteed by a successful build; review AdMob delivery and app URL eligibility.

## v3.4.1 checks
Verify each of the 30 template variants in PDF, JPG and print, long invoices, GST/non-GST, logo/signature, old backup compatibility, default selection and per-bill persistence. Verify ready dialog on small/large screens, all export actions, and the ad-free ready dialog. Existing app dialogs share the new theme. Live ad fill and store review remain pending.


## v3.5.2 fullscreen checks
Verify limited Home-return interstitials, optional rewarded ad completion and expiry, opt-out and UMP, no ads on billing/export screens, no blocking on offline/no-fill and no payment gates. Do not click live ads in testing. The new rewarded and interstitial ad units may need approval/serving time.
