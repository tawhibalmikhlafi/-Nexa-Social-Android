-- Nexa Worlds: membership, permissions, shared spaces, comments and events.
-- Functions used by RLS are kept outside the exposed public API schema.
create schema if not exists nexa_internal;
grant usage on schema nexa_internal to authenticated;

alter table public.nexa_world_members
  add column if not exists role text not null default 'MEMBER'
  check (role in ('MEMBER','MODERATOR'));

create table if not exists public.nexa_world_bans (
  world_id uuid not null references public.nexa_worlds(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  banned_by uuid not null references auth.users(id),
  created_at timestamptz not null default now(),
  primary key (world_id,user_id)
);
create table if not exists public.nexa_world_requests (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.nexa_worlds(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'PENDING' check (status in ('PENDING','APPROVED','REJECTED')),
  created_at timestamptz not null default now(),
  reviewed_at timestamptz,
  unique (world_id,user_id)
);
create table if not exists public.nexa_world_invitations (
  id uuid primary key default gen_random_uuid(),
  world_id uuid not null references public.nexa_worlds(id) on delete cascade,
  recipient_id uuid not null references auth.users(id) on delete cascade,
  invited_by uuid not null references auth.users(id),
  status text not null default 'PENDING' check (status in ('PENDING','ACCEPTED','DECLINED')),
  created_at timestamptz not null default now(),
  unique (world_id,recipient_id)
);

create or replace function nexa_internal.world_member(p_world_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
 select exists(
   select 1 from public.nexa_world_members m
   where m.world_id = p_world_id and m.user_id = (select auth.uid())
 );
$$;
create or replace function nexa_internal.world_moderator(p_world_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
 select exists(select 1 from public.nexa_worlds w where w.id=p_world_id and w.owner_id=(select auth.uid()))
 or exists(
   select 1 from public.nexa_world_members m
   where m.world_id=p_world_id and m.user_id=(select auth.uid()) and m.role='MODERATOR'
 );
$$;
create or replace function nexa_internal.world_access(p_world_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
 select exists(
   select 1 from public.nexa_worlds w where w.id=p_world_id
   and (w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED')
     or w.owner_id=(select auth.uid())
     or exists(select 1 from public.nexa_world_members m where m.world_id=w.id and m.user_id=(select auth.uid()))
     or exists(select 1 from public.nexa_world_invitations i where i.world_id=w.id and i.recipient_id=(select auth.uid()) and i.status='PENDING')
   )
 );
$$;
create or replace function nexa_internal.world_can_post(p_world_id uuid)
returns boolean language sql stable security definer set search_path = ''
as $$
 select exists(
   select 1 from public.nexa_worlds w
   where w.id=p_world_id and
   (w.owner_id=(select auth.uid()) or exists(
       select 1 from public.nexa_world_members m
       where m.world_id=w.id and m.user_id=(select auth.uid())
   ))
 );
$$;

revoke all on function nexa_internal.world_member(uuid) from public, anon;
revoke all on function nexa_internal.world_moderator(uuid) from public, anon;
revoke all on function nexa_internal.world_access(uuid) from public, anon;
revoke all on function nexa_internal.world_can_post(uuid) from public, anon;
grant execute on function nexa_internal.world_member(uuid),nexa_internal.world_moderator(uuid),
    nexa_internal.world_access(uuid),nexa_internal.world_can_post(uuid) to authenticated;

drop policy if exists nexa_worlds_read on public.nexa_worlds;
create policy nexa_worlds_read on public.nexa_worlds for select to authenticated
 using (nexa_internal.world_access(id));

drop policy if exists nexa_world_members_read on public.nexa_world_members;
create policy nexa_world_members_read on public.nexa_world_members for select to authenticated
 using (user_id=(select auth.uid()) or nexa_internal.world_access(world_id));
drop policy if exists nexa_world_members_join on public.nexa_world_members;
create policy nexa_world_members_join on public.nexa_world_members for insert to authenticated
 with check (
   user_id=(select auth.uid())
   and role='MEMBER'
   and exists(select 1 from public.nexa_worlds w where w.id=world_id
              and w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED'))
   and not exists(select 1 from public.nexa_world_bans b where b.world_id=world_id and b.user_id=(select auth.uid()))
 );
drop policy if exists nexa_world_members_role_owner on public.nexa_world_members;
create policy nexa_world_members_role_owner on public.nexa_world_members for update to authenticated
 using (exists(select 1 from public.nexa_worlds w where w.id=world_id and w.owner_id=(select auth.uid())))
 with check (exists(select 1 from public.nexa_worlds w where w.id=world_id and w.owner_id=(select auth.uid())));
drop policy if exists nexa_world_members_remove_moderator on public.nexa_world_members;
create policy nexa_world_members_remove_moderator on public.nexa_world_members for delete to authenticated
 using (nexa_internal.world_moderator(world_id));

alter table public.nexa_world_bans enable row level security;
create policy world_bans_read on public.nexa_world_bans for select to authenticated
 using (user_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy world_bans_moderate on public.nexa_world_bans for insert to authenticated
 with check (nexa_internal.world_moderator(world_id) and banned_by=(select auth.uid())
   and not exists (select 1 from public.nexa_worlds w where w.id=world_id and w.owner_id=user_id));
create policy world_bans_lift on public.nexa_world_bans for delete to authenticated
 using (nexa_internal.world_moderator(world_id));

alter table public.nexa_world_requests enable row level security;
create policy world_requests_read on public.nexa_world_requests for select to authenticated
 using (user_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy world_requests_submit on public.nexa_world_requests for insert to authenticated
 with check (
  user_id=(select auth.uid()) and status='PENDING'
  and exists(select 1 from public.nexa_worlds w where w.id=world_id and w.privacy='PRIVATE')
  and not exists(select 1 from public.nexa_world_bans b where b.world_id=world_id and b.user_id=(select auth.uid()))
 );
create policy world_requests_cancel on public.nexa_world_requests for delete to authenticated
 using (user_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));

alter table public.nexa_world_invitations enable row level security;
create policy world_invitations_read on public.nexa_world_invitations for select to authenticated
 using (recipient_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy world_invitations_create on public.nexa_world_invitations for insert to authenticated
 with check (invited_by=(select auth.uid()) and nexa_internal.world_moderator(world_id)
   and not exists(select 1 from public.nexa_world_bans b where b.world_id=world_id and b.user_id=recipient_id));
create policy world_invitations_delete on public.nexa_world_invitations for delete to authenticated
 using (recipient_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));

create or replace function public.nexa_world_accept_invitation(p_invitation_id uuid,p_accept boolean)
returns boolean language plpgsql security definer set search_path=''
as $$
declare v_inv public.nexa_world_invitations%rowtype;
begin
 select * into v_inv from public.nexa_world_invitations where id=p_invitation_id for update;
 if not found or v_inv.recipient_id is distinct from auth.uid() or v_inv.status<>'PENDING' then
   raise exception 'Invitation unavailable' using errcode='42501';
 end if;
 if p_accept then
  if exists(select 1 from public.nexa_world_bans where world_id=v_inv.world_id and user_id=v_inv.recipient_id) then
     raise exception 'World membership restricted' using errcode='42501';
  end if;
  insert into public.nexa_world_members(world_id,user_id)
     values (v_inv.world_id,v_inv.recipient_id) on conflict do nothing;
 end if;
 update public.nexa_world_invitations set status=case when p_accept then 'ACCEPTED' else 'DECLINED' end where id=p_invitation_id;
 return true;
end $$;
create or replace function public.nexa_world_review_request(p_request_id uuid,p_approve boolean)
returns boolean language plpgsql security definer set search_path=''
as $$
declare v_req public.nexa_world_requests%rowtype;
begin
 select * into v_req from public.nexa_world_requests where id=p_request_id for update;
 if not found or not nexa_internal.world_moderator(v_req.world_id) or v_req.status<>'PENDING' then
   raise exception 'Insufficient world permissions' using errcode='42501';
 end if;
 if p_approve then
  if exists(select 1 from public.nexa_world_bans where world_id=v_req.world_id and user_id=v_req.user_id) then
    raise exception 'User is banned' using errcode='42501';
  end if;
  insert into public.nexa_world_members(world_id,user_id) values(v_req.world_id,v_req.user_id)
   on conflict do nothing;
 end if;
 update public.nexa_world_requests
 set status=case when p_approve then 'APPROVED' else 'REJECTED' end,reviewed_at=now()
 where id=p_request_id;
 return true;
end $$;
revoke all on function public.nexa_world_accept_invitation(uuid,boolean),
  public.nexa_world_review_request(uuid,boolean) from public,anon;
grant execute on function public.nexa_world_accept_invitation(uuid,boolean),
 public.nexa_world_review_request(uuid,boolean) to authenticated;

drop policy if exists nexa_world_posts_read on public.nexa_world_posts;
create policy nexa_world_posts_read on public.nexa_world_posts for select to authenticated
 using (nexa_internal.world_access(world_id));
drop policy if exists nexa_world_posts_insert on public.nexa_world_posts;
create policy nexa_world_posts_insert on public.nexa_world_posts for insert to authenticated
 with check (author_id=(select auth.uid()) and nexa_internal.world_can_post(world_id));
drop policy if exists nexa_world_posts_delete on public.nexa_world_posts;
create policy nexa_world_posts_delete on public.nexa_world_posts for delete to authenticated
 using (author_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy nexa_world_posts_update on public.nexa_world_posts for update to authenticated
 using (author_id=(select auth.uid())) with check (author_id=(select auth.uid()));

create table if not exists public.nexa_world_post_comments(
 id uuid primary key default gen_random_uuid(),
 post_id uuid not null references public.nexa_world_posts(id) on delete cascade,
 author_id uuid not null references auth.users(id) on delete cascade,
 parent_id uuid references public.nexa_world_post_comments(id) on delete cascade,
 body text not null check (char_length(btrim(body)) between 1 and 3000),
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now()
);
create index if not exists world_comments_post_page_idx on public.nexa_world_post_comments(post_id,created_at desc,id desc);
alter table public.nexa_world_post_comments enable row level security;
create policy world_comments_read on public.nexa_world_post_comments for select to authenticated
 using (exists(select 1 from public.nexa_world_posts p where p.id=post_id));
create policy world_comments_create on public.nexa_world_post_comments for insert to authenticated
 with check (
  author_id=(select auth.uid())
  and exists(select 1 from public.nexa_world_posts p
    where p.id=post_id and nexa_internal.world_can_post(p.world_id))
  and (parent_id is null or exists(select 1 from public.nexa_world_post_comments parent where parent.id=parent_id and parent.post_id=post_id))
 );
create policy world_comments_update on public.nexa_world_post_comments for update to authenticated
 using (author_id=(select auth.uid()))
 with check (author_id=(select auth.uid()));
create policy world_comments_delete on public.nexa_world_post_comments for delete to authenticated
 using (author_id=(select auth.uid()) or exists(
  select 1 from public.nexa_world_posts p where p.id=post_id
  and nexa_internal.world_moderator(p.world_id)
 ));

create table if not exists public.nexa_world_events (
 id uuid primary key default gen_random_uuid(),
 world_id uuid not null references public.nexa_worlds(id) on delete cascade,
 creator_id uuid not null references auth.users(id),
 title text not null check(char_length(btrim(title)) between 3 and 160),
 location text not null default '',
 starts_at timestamptz not null,
 created_at timestamptz not null default now()
);
create index if not exists world_events_date_idx on public.nexa_world_events(world_id,starts_at);
alter table public.nexa_world_events enable row level security;
create policy world_events_read on public.nexa_world_events for select to authenticated
 using (nexa_internal.world_access(world_id));
create policy world_events_insert on public.nexa_world_events for insert to authenticated
 with check(creator_id=(select auth.uid()) and nexa_internal.world_moderator(world_id));
create policy world_events_update on public.nexa_world_events for update to authenticated
 using(nexa_internal.world_moderator(world_id)) with check(nexa_internal.world_moderator(world_id));
create policy world_events_delete on public.nexa_world_events for delete to authenticated
 using(nexa_internal.world_moderator(world_id));

create table if not exists public.nexa_world_spaces (
 id uuid primary key default gen_random_uuid(),
 world_id uuid not null references public.nexa_worlds(id) on delete cascade,
 creator_id uuid not null references auth.users(id),
 title text not null check(char_length(btrim(title)) between 3 and 160),
 description text not null default '',
 category text not null default 'DISCUSSION',
 resources jsonb not null default '[]'::jsonb,
 challenges jsonb not null default '[]'::jsonb,
 created_at timestamptz not null default now()
);
create index if not exists world_spaces_date_idx on public.nexa_world_spaces(world_id,created_at desc,id desc);
alter table public.nexa_world_spaces enable row level security;
create policy world_spaces_read on public.nexa_world_spaces for select to authenticated
 using(nexa_internal.world_access(world_id));
create policy world_spaces_insert on public.nexa_world_spaces for insert to authenticated
 with check(creator_id=(select auth.uid()) and nexa_internal.world_can_post(world_id));
create policy world_spaces_update on public.nexa_world_spaces for update to authenticated
 using(creator_id=(select auth.uid()) or nexa_internal.world_moderator(world_id))
 with check(creator_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy world_spaces_delete on public.nexa_world_spaces for delete to authenticated
 using(creator_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));

create table if not exists public.nexa_world_reports (
 id uuid primary key default gen_random_uuid(),
 world_id uuid not null references public.nexa_worlds(id) on delete cascade,
 post_id uuid references public.nexa_world_posts(id) on delete cascade,
 reporter_id uuid not null references auth.users(id) on delete cascade,
 reason text not null check(char_length(btrim(reason)) between 3 and 500),
 created_at timestamptz not null default now()
);
create index if not exists world_reports_world_idx on public.nexa_world_reports(world_id,created_at desc);
alter table public.nexa_world_reports enable row level security;
create policy world_reports_read on public.nexa_world_reports for select to authenticated
 using(reporter_id=(select auth.uid()) or nexa_internal.world_moderator(world_id));
create policy world_reports_submit on public.nexa_world_reports for insert to authenticated
 with check(reporter_id=(select auth.uid()) and nexa_internal.world_access(world_id)
  and (post_id is null or exists (select 1 from public.nexa_world_posts p where p.id=post_id and p.world_id=world_id)));
create policy world_reports_delete on public.nexa_world_reports for delete to authenticated
 using(nexa_internal.world_moderator(world_id));

create index if not exists worlds_owner_fk_idx on public.nexa_worlds(owner_id);
create index if not exists world_posts_author_fk_idx on public.nexa_world_posts(author_id);
create index if not exists world_invites_recipient_idx on public.nexa_world_invitations(recipient_id,status);
create index if not exists world_requests_pending_idx on public.nexa_world_requests(world_id,status);
create index if not exists world_members_role_idx on public.nexa_world_members(world_id,role);
create index if not exists world_posts_cursor_idx on public.nexa_world_posts(world_id,created_at desc,id desc);

-- Refresh notifications only. All content is refetched through JWT RLS-protected HTTP.
do $$
declare t text;
begin
 foreach t in array array['nexa_world_post_comments','nexa_world_events','nexa_world_spaces','nexa_world_requests','nexa_world_invitations'] loop
  if not exists(select 1 from pg_publication_tables where pubname='supabase_realtime' and schemaname='public' and tablename=t) then
   execute format('alter publication supabase_realtime add table public.%I',t);
  end if;
 end loop;
end $$;
notify pgrst, 'reload schema';
