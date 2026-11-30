-- ReiFold workspace storage: one JSON workspace per user. `version` is the
-- optimistic-concurrency token: the client updates with `owner_id` and the
-- previous `version` in the filter and a fresh `version` in the body.

create table public.reifold_workspaces (
  owner_id uuid primary key references auth.users (id) on delete cascade,
  workspace jsonb not null,
  version uuid not null,
  constraint reifold_workspaces_workspace_object
    check (jsonb_typeof(workspace) = 'object')
);

comment on table public.reifold_workspaces is
  'Saved ReiFold workspace per user; version is the optimistic concurrency token.';

alter table public.reifold_workspaces enable row level security;

-- Supabase grants new public tables to anon/authenticated by default, and
-- policies alone do not take those grants back.
revoke all on table public.reifold_workspaces from public, anon, authenticated;
grant select, insert, update on table public.reifold_workspaces to authenticated;

create policy "reifold_workspaces_select_own"
  on public.reifold_workspaces
  for select
  to authenticated
  using ((select auth.uid()) = owner_id);

create policy "reifold_workspaces_insert_own"
  on public.reifold_workspaces
  for insert
  to authenticated
  with check ((select auth.uid()) = owner_id);

create policy "reifold_workspaces_update_own"
  on public.reifold_workspaces
  for update
  to authenticated
  using ((select auth.uid()) = owner_id)
  with check ((select auth.uid()) = owner_id);

-- No delete policy and no delete grant: web clients cannot delete rows. Rows
-- leave only through the auth.users foreign-key cascade.
