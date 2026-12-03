
create or replace function pulse_internal.notice_trigger() returns trigger language plpgsql security definer set search_path='' as $$
begin
 case TG_TABLE_NAME
 when 'pulse_kingdom_invites' then
 perform pulse_internal.send_notice(new.user_id,'invites','دعوة مملكة','وصلتك دعوة للانضمام إلى مملكة نبض.','kingdoms','kingdom:'||new.kingdom_id||':'||new.created_at);
 when 'pulse_private_invites' then
 perform pulse_internal.send_notice(new.recipient_id,'invites','دعوة تحدٍّ','وصلتك دعوة إلى تحدٍّ خاص.','private','private:'||new.event_id);
 when 'pulse_shop_orders' then
 if new.buyer_id<>new.recipient_id then perform pulse_internal.send_notice(new.recipient_id,'gifts','هدية جديدة','أرسل لك صديق هدية تقديرية.','gifts','gift:'||new.id);end if;
 when 'pulse_appeals' then
 if old.status<>new.status then perform pulse_internal.send_notice(new.user_id,'results','نتيجة الاعتراض','تمت مراجعة اعتراضك.','justice','appeal:'||new.id||':'||new.status);end if;
 else null;
 end case;return new;
end $$;
