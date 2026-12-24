# BillNexa 3.4.1 — Alternative store release

Package: in.pixelfire.billnexa; version code 19; min Android 6; target Android 16.

## Build and publish
1. Create or reuse the correct **app-signing** keystore locally. Keep encrypted backups; do not commit credentials. Preserve the signing key of any previous public APK.
2. Configure BILLNEXA_KEYSTORE_BASE64, BILLNEXA_STORE_PASSWORD, BILLNEXA_KEY_ALIAS and BILLNEXA_KEY_PASSWORD in Actions secrets. Run Build BillNexa APK manually with signed_release=true.
3. Download BillNexa-signed-distribution-APK. Verify its signature, certificate and SHA-256 checksum. Install on a real phone and test an update from the previous signed version without losing records.
4. PhonePe Appstore developer portal: https://developer.phonepeappstore.com/ . Samsung Galaxy Store Seller Portal: https://seller.samsungapps.com/ . Create developer accounts, complete current verification and submit the signed APK, real screenshots, icon, public privacy URL, support details and store declarations. Approval is not guaranteed.

## Store listing draft
Title: BillNexa – Bill & Invoice Maker
Short description: Create bills, GST invoices and quotations; manage stock and payments offline.
Full description: BillNexa is a native Android billing workspace for retailers, freelancers and small businesses. Create and share PDF or JPG bills, organize customers and products, track outstanding payments, manage optional inventory and export local backups. Tax compliance must be checked independently. No payments are processed by the app.

## Ads phase (integrated; verification pending)
Start.io SDK 5.5.2, App ID 211789405. One banner per eligible browsing screen, opt-in advertising preference, debug test ads, release live ads, no splash/return/interstitial calls. Privacy policy updated. Confirm chosen store eligibility, account/payment approval, app URL, advertising declarations and any app-ads.txt requirement with Start.io. Test consent, no-fill, offline behaviour and lifecycle. Review the merged manifest and current SDK data disclosures before publishing; never click live ads for testing.

## Release QA (pending)
- Clean installation and signed upgrade; offline launch and migration; backup and restore.
- Standard/GST bills, quotation conversion, duplicate numbering, discount and tax totals.
- Inventory edit/delete reversal; payment ledger and dashboard totals.
- History sorting and filters; small screens, large text, keyboard and navigation.
- Handwritten and imported signatures, PDF/JPG, multi-page print and sharing.
- Check public policy pages and store forms against the exact shipped APK.

## v3.4.1 advertising placement QA
- One inline banner at the end of eligible browsing screens: Home, Bills, Customers, Items, Product Bill Studio, Inventory, Reports, Quotations and Ledger. No editor, preview, signature, payment dialog, export, settings or privacy page placement.
- Test navigation, scroll, rotation, keyboard and offline use; failed banner requests collapse the slot. More > Advertising & privacy shows the last callback status for the session. A live banner is not guaranteed by a successful build; review Start.io delivery and app URL eligibility.

## v3.4.1 checks
Verify each of the 30 template variants in PDF, JPG and print, long invoices, GST/non-GST, logo/signature, old backup compatibility, default selection and per-bill persistence. Verify ready dialog on small/large screens, all export actions, and the separated opt-in banner. Existing app dialogs share the new theme. Live ad fill and store review remain pending.


## v4.0.24 corrected OPPO release
Use signed `in.pixelfire.billnexa`, version code 44. Complete physical-device tests for account, OTP, Drive authorization, print, backups, unlimited documents and all templates. AdMob replaces Start.io; optional ad choices, no billing or ad gates. Use only the signed release artifact.
