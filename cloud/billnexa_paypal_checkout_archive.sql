-- Admin-only schema for manually reviewed stale or closed checkout records.
-- Never archive based on a PayPal 404 alone: verify merchant dashboard, provider
-- credentials, payment/activation events and entitlement history first. Archive
-- and remove the active-row reference atomically only after owner authorization.
-- If a late provider event is received for an archived ID, investigate manually;
-- do not automatically create another membership or disregard a real payment.
create schema if not exists billnexa_internal;
revoke all on schema billnexa_internal from public, anon, authenticated, service_role;
create table if not exists billnexa_internal.paypal_checkout_archive (
 request_id uuid primary key,
 user_id uuid not null references auth.users(id) on delete cascade,
 plan text not null check(plan in ('monthly','yearly')),
 provider_id text not null unique,
 provider_status text,
 created_at timestamptz not null,
 checked_at timestamptz,
 paid_until timestamptz,
 archived_at timestamptz not null default now(),
 archive_reason text not null
);
alter table billnexa_internal.paypal_checkout_archive enable row level security;
revoke all on table billnexa_internal.paypal_checkout_archive from public, anon, authenticated, service_role;
comment on table billnexa_internal.paypal_checkout_archive is 'Admin-only audit archive of manually reviewed stale or closed BillNexa PayPal checkout agreements. Not accessible to the app.';
