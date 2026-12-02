
-- Virtual coins are non-purchasable and non-redeemable. Only claimed server rewards fund them.
create table public.pulse_shop_catalog(
 id text primary key, title text not null, category text not null check(category in ('frame','theme','badge','gift')),
 price integer not null check(price>0), color text not null, active boolean not null default true
);
insert into public.pulse_shop_catalog(id,title,category,price,color) values
 ('aurora_frame','إطار أورورا','frame',30,'#A78BFA'),('gold_frame','إطار ذهبي','frame',60,'#FFD27C'),
 ('ocean_theme','ثيم المحيط','theme',40,'#38BDF8'),('rose_theme','ثيم وردي','theme',40,'#F472B6'),
 ('star_badge','نجمة النبض','badge',25,'#FFD27C'),('heart_gift','قلب التقدير','gift',10,'#F472B6'),
 ('trophy_gift','كأس التقدير','gift',25,'#FFD27C');
create table public.pulse_shop_orders(
 id uuid primary key default gen_random_uuid(), buyer_id uuid not null references auth.users on delete cascade,
 item_id text not null references public.pulse_shop_catalog, recipient_id uuid not null references auth.users on delete cascade,
 cost integer not null check(cost>0), created_at timestamptz not null default now()
);
create unique index pulse_shop_one_cosmetic on public.pulse_shop_orders(buyer_id,item_id) where buyer_id=recipient_id;
create index pulse_shop_recipient_idx on public.pulse_shop_orders(recipient_id,created_at desc);
create table public.pulse_shop_equipped(
 user_id uuid references auth.users on delete cascade primary key, frame_id text references public.pulse_shop_catalog,
 theme_id text references public.pulse_shop_catalog, badge_id text references public.pulse_shop_catalog
);
alter table public.pulse_shop_catalog enable row level security;
alter table public.pulse_shop_orders enable row level security;
alter table public.pulse_shop_equipped enable row level security;
revoke all on public.pulse_shop_catalog,public.pulse_shop_orders,public.pulse_shop_equipped from public,anon,authenticated;
grant select on public.pulse_shop_catalog,public.pulse_shop_orders,public.pulse_shop_equipped to authenticated;
create policy pulse_shop_catalog_read on public.pulse_shop_catalog for select to authenticated using(active);
create policy pulse_shop_orders_read on public.pulse_shop_orders for select to authenticated using(buyer_id=auth.uid() or recipient_id=auth.uid());
create policy pulse_shop_equipped_read on public.pulse_shop_equipped for select to authenticated using(user_id=auth.uid());
create function pulse_internal.coin_balance(p_user uuid) returns bigint language sql stable security definer set search_path='' as $$
 select greatest(0,coalesce((select sum(case reward when 'xp100' then 100 when 'streak3' then 60 when 'firstwin' then 80 else 0 end) from public.pulse_league_rewards where user_id=p_user),0)-coalesce((select sum(cost) from public.pulse_shop_orders where buyer_id=p_user),0))
$$;
revoke all on function pulse_internal.coin_balance(uuid) from public,anon,authenticated;
create function pulse_internal.shop_wallet() returns jsonb language sql stable security definer set search_path='' as $$
 select case when auth.uid() is null then null else jsonb_build_object('balance',pulse_internal.coin_balance(auth.uid())) end
$$;
create function pulse_internal.shop_buy(p_item text,p_recipient uuid default null) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); target uuid:=coalesce(p_recipient,auth.uid()); item public.pulse_shop_catalog%rowtype;
begin
 if me is null then return false; end if;
 perform pg_advisory_xact_lock(hashtextextended(me::text,902));
 select * into item from public.pulse_shop_catalog where id=p_item and active;
 if not found or pulse_internal.coin_balance(me)<item.price then return false; end if;
 if item.category='gift' then
  if target=me or not exists(select 1 from public.pulse_get_mutual_friends() f where f.id=target) then return false; end if;
 else
  if target<>me or exists(select 1 from public.pulse_shop_orders where buyer_id=me and recipient_id=me and item_id=p_item) then return false; end if;
 end if;
 insert into public.pulse_shop_orders(buyer_id,item_id,recipient_id,cost) values(me,p_item,target,item.price);
 return true;
end $$;
create function pulse_internal.shop_equip(p_item text) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); cat text;
begin
 if me is null then return false; end if;
 select c.category into cat from public.pulse_shop_catalog c join public.pulse_shop_orders o on o.item_id=c.id where c.id=p_item and o.buyer_id=me and o.recipient_id=me and c.active;
 if cat is null or cat='gift' then return false; end if;
 insert into public.pulse_shop_equipped(user_id) values(me) on conflict do nothing;
 update public.pulse_shop_equipped set frame_id=case when cat='frame' then p_item else frame_id end, theme_id=case when cat='theme' then p_item else theme_id end, badge_id=case when cat='badge' then p_item else badge_id end where user_id=me;
 return true;
end $$;
revoke all on function pulse_internal.shop_wallet(),pulse_internal.shop_buy(text,uuid),pulse_internal.shop_equip(text) from public,anon,authenticated;
grant execute on function pulse_internal.shop_wallet(),pulse_internal.shop_buy(text,uuid),pulse_internal.shop_equip(text) to authenticated;
create function public.pulse_shop_wallet() returns jsonb language sql stable security invoker set search_path='' as $$select pulse_internal.shop_wallet()$$;
create function public.pulse_shop_buy(p_item text,p_recipient uuid default null) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.shop_buy(p_item,p_recipient)$$;
create function public.pulse_shop_equip(p_item text) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.shop_equip(p_item)$$;
revoke all on function public.pulse_shop_wallet(),public.pulse_shop_buy(text,uuid),public.pulse_shop_equip(text) from public,anon,authenticated;
grant execute on function public.pulse_shop_wallet(),public.pulse_shop_buy(text,uuid),public.pulse_shop_equip(text) to authenticated;
-- Country is optional and explicitly self-selected, never inferred from location.
create table public.pulse_country_choice(user_id uuid primary key references auth.users on delete cascade default auth.uid(),country text not null check(country in ('YE','SA','AE','EG','JO','OM','IQ','MA','DZ','TN','SD','PS','LB','QA','KW','BH','OTHER')));
alter table public.pulse_country_choice enable row level security;
revoke all on public.pulse_country_choice from public,anon,authenticated;
grant select,insert,update,delete on public.pulse_country_choice to authenticated;
create policy pulse_country_own on public.pulse_country_choice for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
create function pulse_internal.country_summary() returns table(country text,participants bigint,entries bigint) language sql stable security definer set search_path='' as $$
 select c.country,count(distinct c.user_id),count(e.id) from public.pulse_country_choice c join public.pulse_entries e on e.user_id=c.user_id
 where auth.uid() is not null and e.created_at>=now()-interval '30 days'
 group by c.country having count(distinct c.user_id)>=5
$$;
revoke all on function pulse_internal.country_summary() from public,anon,authenticated;
grant execute on function pulse_internal.country_summary() to authenticated;
create function public.pulse_country_summary() returns table(country text,participants bigint,entries bigint) language sql stable security invoker set search_path='' as $$select * from pulse_internal.country_summary()$$;
revoke all on function public.pulse_country_summary() from public,anon,authenticated;
grant execute on function public.pulse_country_summary() to authenticated;
