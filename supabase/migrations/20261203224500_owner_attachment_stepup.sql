create or replace function nexa_owner_internal.ticket_files(p_op text,p_ticket uuid,p_file uuid default null,p_name text default null,p_mime text default null,p_data text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); ticket_owner uuid; staff boolean; bytes bytea; result jsonb; new_id uuid;
begin
 if me is null then raise exception 'AUTH_REQUIRED' using errcode='42501'; end if;
 select user_id into ticket_owner from public.nexa_support_tickets where id=p_ticket for update;
 if not found then raise exception 'TICKET_UNAVAILABLE' using errcode='42501'; end if;
 staff:=coalesce(public.nexa_owner_sensitive_access(),false) or (coalesce(auth.jwt()->>'aal','')='aal2' and exists(select 1 from nexa_owner_internal.delegates where user_id=me and role='SUPPORT'));
 if me<>ticket_owner and not staff then raise exception 'TICKET_UNAVAILABLE' using errcode='42501'; end if;
 case p_op
 when 'list' then
  select coalesce(jsonb_agg(jsonb_build_object('id',id,'filename',filename,'mime',mime,'size',octet_length(content),'created_at',created_at,'can_remove',sender_id=me) order by created_at),'[]'::jsonb) into result from nexa_owner_internal.support_attachments where ticket_id=p_ticket;
 when 'add' then
  if p_mime not in ('image/jpeg','image/png','application/pdf') or p_mime is null or coalesce(length(p_data),0) not between 4 and 1398104 then raise exception 'INVALID_ATTACHMENT'; end if;
  if (select count(*) from nexa_owner_internal.support_attachments where ticket_id=p_ticket)>=10 or (select count(*) from nexa_owner_internal.support_attachments where sender_id=me and created_at>now()-interval '1 day')>=20 then raise exception 'ATTACHMENT_LIMIT'; end if;
  bytes:=decode(p_data,'base64');
  if octet_length(bytes) not between 1 and 1048576 or
   not (case p_mime when 'image/jpeg' then substring(bytes from 1 for 3)=decode('ffd8ff','hex') when 'image/png' then substring(bytes from 1 for 8)=decode('89504e470d0a1a0a','hex') when 'application/pdf' then substring(bytes from 1 for 5)=convert_to('%PDF-','UTF8') else false end)
   then raise exception 'INVALID_ATTACHMENT'; end if;
  insert into nexa_owner_internal.support_attachments(ticket_id,sender_id,filename,mime,content) values(p_ticket,me,left(regexp_replace(coalesce(nullif(trim(p_name),''),'attachment'),'[[:cntrl:]/\\]','_','g'),100),p_mime,bytes) returning id into new_id;
  if me=ticket_owner then update public.nexa_support_tickets set status='OPEN',updated_at=now() where id=p_ticket; end if;
  result:=to_jsonb(new_id);
 when 'get' then
  select jsonb_build_object('filename',filename,'mime',mime,'data',encode(content,'base64')) into result from nexa_owner_internal.support_attachments where id=p_file and ticket_id=p_ticket;
  if not found then raise exception 'FILE_UNAVAILABLE' using errcode='42501'; end if;
 when 'remove' then
  delete from nexa_owner_internal.support_attachments where id=p_file and ticket_id=p_ticket and sender_id=me; result:=to_jsonb(found);
 else raise exception 'INVALID_OPERATION';
 end case;
 return result;
end $$;

revoke all on function nexa_owner_internal.ticket_files(text,uuid,uuid,text,text,text) from public,anon;
grant execute on function nexa_owner_internal.ticket_files(text,uuid,uuid,text,text,text) to authenticated;
