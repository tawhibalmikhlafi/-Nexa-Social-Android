-- Private group images. Public groups may be discovered, but media remains signed.
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values ('group-media','group-media',false,10485760,array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set public=false,file_size_limit=10485760,allowed_mime_types=excluded.allowed_mime_types;

drop policy if exists nexa_group_media_member_read on storage.objects;
create policy nexa_group_media_member_read on storage.objects for select to authenticated
using (bucket_id='group-media' and (select auth.uid()) is not null and exists (
 select 1 from public.groups g
 where g.id::text=(storage.foldername(name))[3]
 and (g.privacy='public' or public.nexa_is_group_member(g.id,(select auth.uid())))
));
drop policy if exists nexa_group_media_upload on storage.objects;
create policy nexa_group_media_upload on storage.objects for insert to authenticated
with check (bucket_id='group-media'
 and (storage.foldername(name))[1]=(select auth.uid())::text
 and (storage.foldername(name))[2]='groups'
 and exists (select 1 from public.groups g where g.id::text=(storage.foldername(name))[3]
 and not g.is_archived and public.nexa_is_group_member(g.id,(select auth.uid()))
 and ((storage.foldername(name))[4]='posts' or public.nexa_is_group_admin(g.id,(select auth.uid())))));
drop policy if exists nexa_group_media_owner_delete on storage.objects;
create policy nexa_group_media_owner_delete on storage.objects for delete to authenticated
using (bucket_id='group-media' and
 ((storage.foldername(name))[1]=(select auth.uid())::text or exists (
 select 1 from public.groups g where g.id::text=(storage.foldername(name))[3]
 and public.nexa_is_group_admin(g.id,(select auth.uid())))));
