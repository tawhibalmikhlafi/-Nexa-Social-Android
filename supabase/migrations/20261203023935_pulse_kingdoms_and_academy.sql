
-- Permanent social teams. Membership actions are atomic and leader-controlled.
create table public.pulse_kingdoms(id uuid primary key default gen_random_uuid(),owner_id uuid not null references auth.users on delete cascade,name text not null check(char_length(trim(name)) between 3 and 60),description text not null default '' check(char_length(description)<=500),emblem text not null default 'crown' check(emblem in ('crown','star','shield','flame')),private boolean not null default false,created_at timestamptz not null default now());
create table public.pulse_kingdom_members(kingdom_id uuid references public.pulse_kingdoms on delete cascade,user_id uuid references auth.users on delete cascade,role text not null check(role in ('leader','member')),joined_at timestamptz not null default now(),primary key(kingdom_id,user_id));
create table public.pulse_kingdom_invites(kingdom_id uuid references public.pulse_kingdoms on delete cascade,user_id uuid references auth.users on delete cascade,created_at timestamptz not null default now(),primary key(kingdom_id,user_id));
create function pulse_internal.kingdom_member(p_id uuid) returns boolean language sql stable security definer set search_path='' as $$select auth.uid() is not null and exists(select 1 from public.pulse_kingdom_members where kingdom_id=p_id and user_id=auth.uid())$$;
create function pulse_internal.kingdom_visible(p_id uuid) returns boolean language sql stable security definer set search_path='' as $$select auth.uid() is not null and exists(select 1 from public.pulse_kingdoms k where k.id=p_id and(not k.private or k.owner_id=auth.uid() or pulse_internal.kingdom_member(p_id) or exists(select 1 from public.pulse_kingdom_invites i where i.kingdom_id=p_id and i.user_id=auth.uid())))$$;
alter table public.pulse_kingdoms enable row level security;
alter table public.pulse_kingdom_members enable row level security;
alter table public.pulse_kingdom_invites enable row level security;
revoke all on public.pulse_kingdoms,public.pulse_kingdom_members,public.pulse_kingdom_invites from public,anon,authenticated;
grant select on public.pulse_kingdoms,public.pulse_kingdom_members,public.pulse_kingdom_invites to authenticated;
create policy kingdoms_read on public.pulse_kingdoms for select to authenticated using(pulse_internal.kingdom_visible(id));
create policy kingdoms_members_read on public.pulse_kingdom_members for select to authenticated using(pulse_internal.kingdom_member(kingdom_id) or user_id=auth.uid());
create policy kingdoms_invites_read on public.pulse_kingdom_invites for select to authenticated using(user_id=auth.uid() or exists(select 1 from public.pulse_kingdoms k where k.id=kingdom_id and k.owner_id=auth.uid()));
create function pulse_internal.kingdom_action(p_action text,p_id uuid default null,p_name text default '',p_description text default '',p_emblem text default 'crown',p_private boolean default false,p_user uuid default null) returns boolean language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); k public.pulse_kingdoms%rowtype; new_id uuid;
begin
 if me is null then return false;end if;
 perform pg_advisory_xact_lock(hashtextextended(me::text,810));
 if p_action='create' then
   if (select count(*) from public.pulse_kingdoms where owner_id=me)>=3 then return false;end if;
   insert into public.pulse_kingdoms(owner_id,name,description,emblem,private) values(me,trim(p_name),trim(p_description),p_emblem,p_private) returning id into new_id;
   insert into public.pulse_kingdom_members values(new_id,me,'leader',now());return true;
 end if;
 select * into k from public.pulse_kingdoms where id=p_id for update;
 if not found then return false;end if;
 if p_action='join' then
   if k.private and not exists(select 1 from public.pulse_kingdom_invites where kingdom_id=p_id and user_id=me) then return false;end if;
   if (select count(*) from public.pulse_kingdom_members where kingdom_id=p_id)>=100 then return false;end if;
   insert into public.pulse_kingdom_members(kingdom_id,user_id,role) values(p_id,me,'member') on conflict do nothing;
   if not found then return false;end if;
   delete from public.pulse_kingdom_invites where kingdom_id=p_id and user_id=me;return true;
 elsif p_action='leave' and k.owner_id<>me then
   delete from public.pulse_kingdom_members where kingdom_id=p_id and user_id=me;return found;
 elsif p_action='decline' then
   delete from public.pulse_kingdom_invites where kingdom_id=p_id and user_id=me;return found;
 elsif k.owner_id=me then
   if p_action='invite' and p_user<>me and exists(select 1 from public.pulse_get_mutual_friends() f where f.id=p_user) and not exists(select 1 from public.pulse_kingdom_members where kingdom_id=p_id and user_id=p_user) then
     if (select count(*) from public.pulse_kingdom_invites where kingdom_id=p_id)>=100 then return false;end if;
     insert into public.pulse_kingdom_invites(kingdom_id,user_id) values(p_id,p_user) on conflict do nothing;return found;
   elsif p_action='remove' and p_user<>me then
     delete from public.pulse_kingdom_members where kingdom_id=p_id and user_id=p_user;return found;
   elsif p_action='edit' then
     update public.pulse_kingdoms set name=trim(p_name),description=trim(p_description),emblem=p_emblem,private=p_private where id=p_id;return true;
   end if;
 end if;
 return false;
end $$;
revoke all on function pulse_internal.kingdom_member(uuid),pulse_internal.kingdom_visible(uuid),pulse_internal.kingdom_action(text,uuid,text,text,text,boolean,uuid) from public,anon,authenticated;
grant execute on function pulse_internal.kingdom_member(uuid),pulse_internal.kingdom_visible(uuid),pulse_internal.kingdom_action(text,uuid,text,text,text,boolean,uuid) to authenticated;
create function public.pulse_kingdom_action(p_action text,p_id uuid default null,p_name text default '',p_description text default '',p_emblem text default 'crown',p_private boolean default false,p_user uuid default null) returns boolean language sql security invoker set search_path='' as $$select pulse_internal.kingdom_action(p_action,p_id,p_name,p_description,p_emblem,p_private,p_user)$$;
revoke all on function public.pulse_kingdom_action(text,uuid,text,text,text,boolean,uuid) from public,anon,authenticated;
grant execute on function public.pulse_kingdom_action(text,uuid,text,text,text,boolean,uuid) to authenticated;
create view public.pulse_kingdom_roster with(security_invoker=true) as select m.*,coalesce(p.display_name,p.username,'عضو') display_name from public.pulse_kingdom_members m left join public.profiles p on p.id=m.user_id;
revoke all on public.pulse_kingdom_roster from public,anon,authenticated;
grant select on public.pulse_kingdom_roster to authenticated;
-- Academy: curated lessons and one graded assessment per lesson, answer hidden on server.
create table public.pulse_academy_lessons(id text primary key,track text not null,level integer not null check(level between 1 and 3),title text not null,lesson text not null,question text not null,options text[] not null check(cardinality(options)=4),published boolean not null default true);
create table pulse_internal.academy_answers(lesson_id text primary key references public.pulse_academy_lessons on delete cascade,correct integer not null check(correct between 0 and 3));
create table public.pulse_academy_progress(user_id uuid references auth.users on delete cascade,lesson_id text references public.pulse_academy_lessons on delete cascade,passed_at timestamptz not null default now(),primary key(user_id,lesson_id));
alter table public.pulse_academy_lessons enable row level security;
alter table public.pulse_academy_progress enable row level security;
revoke all on public.pulse_academy_lessons,public.pulse_academy_progress,pulse_internal.academy_answers from public,anon,authenticated;
grant select on public.pulse_academy_lessons,public.pulse_academy_progress to authenticated;
create policy academy_lessons_read on public.pulse_academy_lessons for select to authenticated using(published);
create policy academy_progress_read on public.pulse_academy_progress for select to authenticated using(user_id=auth.uid());
insert into public.pulse_academy_lessons(id,track,level,title,lesson,question,options) values
('code1','البرمجة',1,'المتغيرات','المتغير اسم لقيمة يمكن استخدامها أو تحديثها داخل البرنامج. اختر اسمًا يوضح معنى القيمة.','ما وظيفة المتغير؟',array['حذف البرنامج','تخزين قيمة','تشغيل الشاشة','إغلاق الاتصال']),
('code2','البرمجة',2,'الشروط','تسمح الشروط بتنفيذ تعليمات مختلفة حسب نتيجة اختبار منطقي.','ما نتيجة الشرط إذا كانت القيمة 8 أكبر من 5؟',array['خطأ','غير محدد','صحيح','صفر']),
('code3','البرمجة',3,'اختبار البرمجيات','الاختبار يتحقق من سلوك البرنامج في حالات محددة، بما فيها حالات الخطأ والحدود.','ما أفضل اختبار لدالة قسمة؟',array['اختبار القيم الصحيحة والصفر','اختبار لون الشاشة فقط','تجاهل الأخطاء','اختبار اسم الملف']),
('lang1','اللغات',1,'التحية الإنجليزية','Hello تعني مرحبًا و Thank you تعني شكرًا.','ما معنى Thank you؟',array['وداعًا','صباح الخير','شكرًا','نعم']),
('lang2','اللغات',2,'السؤال المهذب','Could you help me? طريقة مهذبة لطلب المساعدة.','أي عبارة تطلب المساعدة؟',array['Good night','Could you help me?','I am fine','See you']),
('design1','التصميم',1,'التباين','التباين بين النص والخلفية يساعد على القراءة. استخدم لونًا واضحًا مع خلفية مناسبة.','أي خيار أوضح للقراءة؟',array['رمادي فاتح على أبيض','أسود على أسود','أبيض على أبيض','أبيض على خلفية داكنة']),
('design2','التصميم',2,'التسلسل البصري','العنوان أكبر من الوصف، والعناصر المهمة أكثر بروزًا لتوجيه النظر.','ما الغرض من التسلسل البصري؟',array['توجيه الانتباه','إخفاء النص','زيادة التكرار','حذف العناوين']),
('culture1','الثقافة',1,'المصادر','المعلومة الموثوقة تعتمد على مصدر يمكن التحقق منه، ويفضل المقارنة بين مصادر مستقلة.','ماذا تفعل قبل نشر خبر؟',array['تنشره فورًا','تتحقق من المصدر','تحذف التاريخ','تغير العنوان فقط']);
insert into pulse_internal.academy_answers values('code1',1),('code2',2),('code3',0),('lang1',2),('lang2',1),('design1',3),('design2',0),('culture1',1);
create function pulse_internal.academy_answer(p_lesson text,p_choice integer) returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); l public.pulse_academy_lessons%rowtype; good boolean;
begin
 if me is null or p_choice is null or p_choice not between 0 and 3 then return null;end if;
 select * into l from public.pulse_academy_lessons where id=p_lesson and published;
 if not found then return null;end if;
 if exists(select 1 from public.pulse_academy_lessons b where b.track=l.track and b.level<l.level and b.published and not exists(select 1 from public.pulse_academy_progress p where p.user_id=me and p.lesson_id=b.id)) then return null;end if;
 select correct=p_choice into good from pulse_internal.academy_answers where lesson_id=p_lesson;
 if good then insert into public.pulse_academy_progress(user_id,lesson_id) values(me,p_lesson) on conflict do nothing;end if;
 return jsonb_build_object('correct',good);
end $$;
revoke all on function pulse_internal.academy_answer(text,integer) from public,anon,authenticated;
grant execute on function pulse_internal.academy_answer(text,integer) to authenticated;
create function public.pulse_academy_answer(p_lesson text,p_choice integer) returns jsonb language sql security invoker set search_path='' as $$select pulse_internal.academy_answer(p_lesson,p_choice)$$;
revoke all on function public.pulse_academy_answer(text,integer) from public,anon,authenticated;
grant execute on function public.pulse_academy_answer(text,integer) to authenticated;
