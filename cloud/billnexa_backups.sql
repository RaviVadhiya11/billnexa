-- Apply to a dedicated BillNexa project only. Never expose a service-role key.
begin;
create table if not exists public.billnexa_backups (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  snapshot jsonb not null check (
    jsonb_typeof(snapshot) = 'object'
    and octet_length(snapshot::text) <= 5000000
  )
);
create index if not exists billnexa_backups_owner_latest
  on public.billnexa_backups (user_id, created_at desc, id desc);
alter table public.billnexa_backups enable row level security;
revoke all on public.billnexa_backups from public, anon, authenticated;
grant select, insert, delete on public.billnexa_backups to authenticated;
grant usage, select on sequence public.billnexa_backups_id_seq to authenticated;
create policy billnexa_owner_read on public.billnexa_backups for select to authenticated
  using ((select auth.uid()) = user_id);
create policy billnexa_owner_insert on public.billnexa_backups for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy billnexa_owner_delete on public.billnexa_backups for delete to authenticated
  using ((select auth.uid()) = user_id);
commit;
