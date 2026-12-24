create table public.billnexa_paypal_subscriptions (user_id uuid primary key references auth.users(id) on delete cascade, request_id uuid not null unique default gen_random_uuid(), plan text not null check(plan in ('monthly','yearly')), provider_id text unique, created_at timestamptz not null default now(), checked_at timestamptz,provider_status text,paid_until timestamptz);
alter table public.billnexa_paypal_subscriptions enable row level security;
revoke all on public.billnexa_paypal_subscriptions from public,anon,authenticated;
grant select,insert,update,delete on public.billnexa_paypal_subscriptions to service_role;
create function public.billnexa_apply_paypal_check(p_id text,p_status text,p_paid_until timestamptz,p_checked_at timestamptz) returns boolean language plpgsql security invoker set search_path='' as $$
declare target public.billnexa_paypal_subscriptions%rowtype;
begin
 update public.billnexa_paypal_subscriptions set checked_at=p_checked_at,provider_status=p_status,paid_until=p_paid_until where provider_id=p_id and (checked_at is null or checked_at<p_checked_at) returning * into target;
 if not found then return false; end if;
 if p_paid_until>now() then
 insert into public.billnexa_entitlements(user_id,plan,valid_until,updated_at) values(target.user_id,target.plan,p_paid_until,now()) on conflict(user_id) do update set plan=excluded.plan,valid_until=excluded.valid_until,updated_at=now();
 else delete from public.billnexa_entitlements where user_id=target.user_id; end if;
 return true;
end $$;
revoke all on function public.billnexa_apply_paypal_check(text,text,timestamptz,timestamptz) from public,anon,authenticated;
grant execute on function public.billnexa_apply_paypal_check(text,text,timestamptz,timestamptz) to service_role;