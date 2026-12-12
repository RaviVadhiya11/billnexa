create table if not exists public.billnexa_paypal_events (
 event_id text primary key,event_type text not null,resource_id text,subscription_id text,provider_created_at text,received_at timestamptz not null default now()
);
alter table public.billnexa_paypal_events enable row level security;
revoke all on public.billnexa_paypal_events from public,anon,authenticated;
grant select,insert,update,delete on public.billnexa_paypal_events to service_role;