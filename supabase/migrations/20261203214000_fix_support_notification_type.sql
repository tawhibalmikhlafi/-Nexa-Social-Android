create or replace function public.nexa_notify_owner_support() returns trigger language plpgsql security definer set search_path='' as $$
begin
 insert into public.notifications(user_id,actor_id,type,preview,is_read)
 select r.user_id,new.user_id,'system','طلب دعم جديد: '||new.subject,false from public.nexa_admin_roles r where r.role='OWNER';
 return new;
end $$;
revoke all on function public.nexa_notify_owner_support() from public,anon,authenticated;