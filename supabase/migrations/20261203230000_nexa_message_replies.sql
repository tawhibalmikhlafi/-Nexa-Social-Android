alter table public.messages add column if not exists reply_to_message_id uuid references public.messages(id) on delete set null;
create index if not exists messages_reply_to_message_idx on public.messages(reply_to_message_id) where reply_to_message_id is not null;
create or replace function public.nexa_validate_message_reply() returns trigger language plpgsql security invoker set search_path='' as $$
begin
 if TG_OP='UPDATE' and new.reply_to_message_id is not distinct from old.reply_to_message_id then return new; end if;
 if new.reply_to_message_id is null then return new; end if;
 if new.reply_to_message_id=new.id or not exists(select 1 from public.messages m where m.id=new.reply_to_message_id and m.conversation_id=new.conversation_id and not m.is_deleted) then raise exception 'INVALID_MESSAGE_REPLY' using errcode='23514'; end if;
 if TG_OP='UPDATE' then raise exception 'REPLY_IMMUTABLE' using errcode='42501'; end if;
 return new;
end $$;
revoke all on function public.nexa_validate_message_reply() from public,anon,authenticated;
drop trigger if exists nexa_validate_message_reply on public.messages;
create trigger nexa_validate_message_reply before insert or update of reply_to_message_id on public.messages for each row execute function public.nexa_validate_message_reply();
