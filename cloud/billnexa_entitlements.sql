-- Applied to BillNexa project. Payment writes must use a verified server-only provider integration.
create table if not exists public.billnexa_entitlements (
 user_id uuid primary key references auth.users(id) on delete cascade,
 plan text not null check (plan in ('monthly','yearly')),
 valid_until timestamptz not null,
 updated_at timestamptz not null default now()
);
alter table public.billnexa_entitlements enable row level security;
revoke all on public.billnexa_entitlements from public, anon, authenticated;
grant select on public.billnexa_entitlements to authenticated;
grant select, insert, update, delete on public.billnexa_entitlements to service_role;
create policy billnexa_entitlement_owner_read on public.billnexa_entitlements for select to authenticated using ((select auth.uid())=user_id);
create function public.billnexa_premium_status() returns jsonb language sql stable security invoker set search_path='' as $$
 select coalesce((select jsonb_build_object('active',true,'plan',e.plan,'valid_until',e.valid_until) from public.billnexa_entitlements e where e.user_id=(select auth.uid()) and e.valid_until>now()),jsonb_build_object('active',false))
$$;
revoke all on function public.billnexa_premium_status() from public, anon, authenticated;
grant execute on function public.billnexa_premium_status() to authenticated;
