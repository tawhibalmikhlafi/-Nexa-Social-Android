-- Save group posts, pin announcements, and safely edit text.
alter table public.group_posts add column if not exists pinned_at timestamptz;
create index if not exists group_posts_pinned_feed_idx on public.group_posts(group_id,pinned_at desc nulls last,created_at desc,id desc) where is_deleted=false;
create table if not exists public.group_post_saves (
 post_id uuid not null references public.group_posts(id) on delete cascade,
 user_id uuid not null references public.profiles(id) on delete cascade,
 created_at timestamptz not null default now(),
 primary key(post_id,user_id)
);
alter table public.group_post_saves enable row level security;
drop policy if exists group_post_saves_own_read on public.group_post_saves;
create policy group_post_saves_own_read on public.group_post_saves for select to authenticated
 using (user_id=(select auth.uid()) and exists (select 1 from public.group_posts p where p.id=post_id));
drop policy if exists group_post_saves_own_insert on public.group_post_saves;
create policy group_post_saves_own_insert on public.group_post_saves for insert to authenticated
 with check (user_id=(select auth.uid()) and exists (select 1 from public.group_posts p where p.id=post_id));
drop policy if exists group_post_saves_own_delete on public.group_post_saves;
create policy group_post_saves_own_delete on public.group_post_saves for delete to authenticated using (user_id=(select auth.uid()));
grant select,insert,delete on public.group_post_saves to authenticated;
create or replace function public.nexa_group_post_edit_timestamp()
returns trigger language plpgsql set search_path='public','pg_temp' as $$
begin if new.content is distinct from old.content then new.edited_at=now(); end if; return new; end $$;
drop trigger if exists nexa_group_post_edit_timestamp_trg on public.group_posts;
create trigger nexa_group_post_edit_timestamp_trg before update of content on public.group_posts
 for each row execute function public.nexa_group_post_edit_timestamp();
create or replace function public.nexa_set_group_post_pin(p_post_id uuid,p_pinned boolean)
returns void language plpgsql security definer set search_path='public','pg_temp' as $$
declare v_group_id uuid;
begin
 select group_id into v_group_id from public.group_posts where id=p_post_id and not is_deleted;
 if v_group_id is null or not public.nexa_is_group_admin(v_group_id,(select auth.uid())) then
   raise exception 'GROUP_ADMIN_REQUIRED' using errcode='42501';
 end if;
 update public.group_posts set pinned_at=case when p_pinned then now() else null end where id=p_post_id;
end $$;
revoke all on function public.nexa_set_group_post_pin(uuid,boolean) from public,anon;
grant execute on function public.nexa_set_group_post_pin(uuid,boolean) to authenticated;
revoke update on public.group_posts from authenticated;
grant update(content) on public.group_posts to authenticated;
