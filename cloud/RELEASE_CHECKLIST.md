# BillNexa 4.0 cloud preview — do not publish yet

Provision an isolated Supabase project (not DocNexa), apply billnexa_backups.sql, configure email confirmation, production SMTP, email password recovery, rate limits, and account deletion. Add the project HTTPS URL and **publishable** key to GitHub repository variables BILLNEXA_CLOUD_URL and BILLNEXA_CLOUD_PUBLISHABLE_KEY. Never use service_role or secret keys. Verify Data API grants and RLS with two independent test accounts, including denied cross-account read/write/delete and anonymous access. Test sign-up, verification, sign-in, snapshot save, failed network, backup deletion, restore on fresh install, sign out, expired session, account switching, process death, and upgrade of existing records.

The implementation is account-scoped backup, not simultaneous editing synchronization. The session is kept in memory only. Auto-backup is explicit and only while the session remains active; snapshots remain until manually deleted. Before production add quota/retention controls, password reset UI, account deletion, account/workspace separation, conflict handling and secure persistent session refresh. Existing local records stay untouched unless the user confirms restore. Google Drive uses Android's document picker: the user must choose Drive and complete the save; there is no OAuth or automatic Drive sync.

Ads remain optional and appear only on safe browsing screens and the saved-bill action popup. A bounded retry is not a guarantee of live demand. Do not add ads to authentication, consent, privacy, payment, signature or document editing dialogs. Validate SDK test-mode banner on a real device and live fill through Start.io analytics; never click live ads.

Update public privacy policy, terms, store disclosures and data handling before release. Compile and test the debug APK first, then build a signed APK using the existing signing key. Never replace the live app with a debug-signed APK.

## Email code setup (required before release)
In Authentication → Email Templates, set Confirm signup and Reset password to include the six-digit code `{{ .Token }}`. Use an authenticated custom SMTP sender for public users. The app now has Verify email code and Forgot password dialogs. Test both with real inboxes, including expired codes, before distributing. Account deletion, persistent session refresh, and isolated local workspaces still require implementation.

## 4.0.1 preview
Header account entry, custom login dialog, resend signup verification, and 30 currency choices (two-decimal billing only). Currency is stored with each new bill and product; legacy records default to INR. Dashboard and ledger use the selected workspace currency, with history rows displaying individual currency. Test PDF/print/export for each currency, reports, catalogue restrictions, and verify existing records remain INR. No FX conversion. Debug ads remain test-only; verify signed release on device. Brevo delivery must be checked separately.

## 4.0.2 OTP flow
Signup without a session now transitions directly into a dedicated verification panel. Unconfirmed login also routes there. Email is retained in memory, with resend cooldown, numeric code input, inline validation and automatic session acceptance after successful verification. Recovery has separate password and confirmation fields. Test valid/invalid/expired code, resend, already-registered email, recovery, back navigation and restore. No credentials persisted. Account deletion, persistent secure session refresh, signed release and actual delivery/restore verification remain required.

## 4.0.3 OTP display
Project currently issues eight-digit email codes. Apply both HTML templates from cloud/email-templates/ in Supabase Auth dashboard. Keep OTP length at 8 in Auth settings for this build. The app accepts exactly eight ASCII digits, and an explicit paste action removes whitespace from copied code before validating. Verify newly requested code after installing; old codes may be invalidated by resend. Do not share OTP. Account deletion, persistent sessions, device restore and release tests remain open.

## 4.0.4 authentication UI
Separate sign-in and signup dialogs, password confirmation and reveal, inline validation, autofill hints and automatic recovery request. An explicit password sign-in returning email_not_confirmed may initiate a single resend subject to the existing cooldown; successful new signup does not trigger a duplicate email. Verify first-time signup with a fresh email, resend, recovery, and no account enumeration or excessive email sending. Server accepted a prior OTP verification but this new build and new-user delivery remain untested.
