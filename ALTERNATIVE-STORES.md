# BillNexa 3.1 — Alternative store release

Package: in.pixelfire.billnexa; version code 15; min Android 6; target Android 16.

## Build and publish
1. Create or reuse the correct **app-signing** keystore locally. Keep encrypted backups; do not commit credentials. Preserve the signing key of any previous public APK.
2. Configure BILLNEXA_KEYSTORE_BASE64, BILLNEXA_STORE_PASSWORD, BILLNEXA_KEY_ALIAS and BILLNEXA_KEY_PASSWORD in Actions secrets. Run Build BillNexa APK manually with signed_release=true.
3. Download BillNexa-signed-distribution-APK. Verify its signature, certificate and SHA-256 checksum. Install on a real phone and test an update from the previous signed version without losing records.
4. PhonePe Appstore developer portal: https://developer.phonepeappstore.com/ . Samsung Galaxy Store Seller Portal: https://seller.samsungapps.com/ . Create developer accounts, complete current verification and submit the signed APK, real screenshots, icon, public privacy URL, support details and store declarations. Approval is not guaranteed.

## Store listing draft
Title: BillNexa – Bill & Invoice Maker
Short description: Create bills, GST invoices and quotations; manage stock and payments offline.
Full description: BillNexa is a native Android billing workspace for retailers, freelancers and small businesses. Create and share PDF or JPG bills, organize customers and products, track outstanding payments, manage optional inventory and export local backups. Tax compliance must be checked independently. No payments are processed by the app.

## Ads phase (not enabled)
Candidate: Start.io (https://www.start.io/mobile-monetization/). Confirm eligibility for the chosen store, package and publisher country with the network. Register the real app ID. Prefer a clearly labelled banner on the home dashboard only; no app-open, forced interstitial, editor, signature, bill preview, print, or export ads. Add SDK, consent, privacy disclosures and network permissions together in a separately reviewed update. Test no-fill, offline behaviour and lifecycle; never pass invoice/customer data to the network. Do not click live ads for testing.

## Release QA (pending)
- Clean installation and signed upgrade; offline launch and migration; backup and restore.
- Standard/GST bills, quotation conversion, duplicate numbering, discount and tax totals.
- Inventory edit/delete reversal; payment ledger and dashboard totals.
- History sorting and filters; small screens, large text, keyboard and navigation.
- Handwritten and imported signatures, PDF/JPG, multi-page print and sharing.
- Check public policy pages and store forms against the exact shipped APK.
