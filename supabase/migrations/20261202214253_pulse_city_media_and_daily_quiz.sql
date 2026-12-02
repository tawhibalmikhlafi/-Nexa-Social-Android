
alter table public.pulse_league_entries add column image_path text,add column video_path text;
alter table public.pulse_league_entries add constraint pulse_league_one_media check(num_nonnulls(image_path,video_path)<=1);
alter table public.pulse_league_entries drop constraint pulse_league_entries_body_check;
alter table public.pulse_league_entries add constraint pulse_league_entries_body_check check(char_length(trim(body))<=1000 and (char_length(trim(body))>0 or image_path is not null or video_path is not null));
grant insert(image_path,video_path) on public.pulse_league_entries to authenticated;
alter policy league_entries_write on public.pulse_league_entries with check(user_id=auth.uid() and exists(
 select 1 from public.pulse_league_events e where e.id=event_id and now()>=e.starts_at and now()<e.ends_at and (e.kind<>'private' or (image_path is null and video_path is null)))
 and (image_path is null or split_part(image_path,'/',1)=auth.uid()::text)
 and (video_path is null or split_part(video_path,'/',1)=auth.uid()::text));
create or replace view public.pulse_league_scores with(security_invoker=true) as
select s.id,s.event_id,s.user_id,s.body,s.created_at,m.team,m.world_id,coalesce(t.votes,0) votes,
 coalesce(p.display_name,p.username,'مشارك') display_name,s.image_path,s.video_path
from public.pulse_league_entries s join public.pulse_league_members m using(event_id,user_id)
left join pulse_internal.league_vote_totals() t on t.entry_id=s.id left join public.profiles p on p.id=s.user_id;
-- Quiz bank: answers never appear in the exposed tables.
create table pulse_internal.quiz_bank(id integer primary key,question text not null,options text[] not null,correct integer not null check(correct between 0 and 3));
revoke all on pulse_internal.quiz_bank from public,anon,authenticated;
insert into pulse_internal.quiz_bank values
 (1,'كم عدد أضلاع المثلث؟',array['اثنان','ثلاثة','أربعة','خمسة'],1),
 (2,'ما أكبر محيط على الأرض؟',array['الهندي','الأطلسي','الهادئ','المتجمد الشمالي'],2),
 (3,'ما الكوكب المعروف بالكوكب الأحمر؟',array['الزهرة','المريخ','زحل','عطارد'],1),
 (4,'كم دقيقة في ساعتين؟',array['60','90','120','180'],2),
 (5,'ما الغاز الذي تمتصه النباتات أثناء البناء الضوئي؟',array['الأكسجين','الهيليوم','الهيدروجين','ثاني أكسيد الكربون'],3),
 (6,'أي عدد أولي؟',array['9','15','17','21'],2),
 (7,'ما وحدة قياس شدة التيار الكهربائي؟',array['الأمبير','الفولت','الواط','المتر'],0),
 (8,'ما أكبر عضو في جسم الإنسان؟',array['القلب','الجلد','الكبد','الرئة'],1);
create table public.pulse_quiz_attempts(user_id uuid references auth.users on delete cascade,round date not null,question_id integer references pulse_internal.quiz_bank,correct boolean not null,answered_at timestamptz default now(),primary key(user_id,round,question_id));
alter table public.pulse_quiz_attempts enable row level security;
revoke all on public.pulse_quiz_attempts from public,anon,authenticated;
grant select on public.pulse_quiz_attempts to authenticated;
create policy pulse_quiz_attempts_self on public.pulse_quiz_attempts for select to authenticated using(user_id=auth.uid());
create function pulse_internal.quiz_questions() returns table(id integer,question text,options text[],answered boolean) language sql stable security definer set search_path='' as $$
 select b.id,b.question,b.options,exists(select 1 from public.pulse_quiz_attempts a where a.user_id=auth.uid() and a.round=(now() at time zone 'UTC')::date and a.question_id=b.id)
 from pulse_internal.quiz_bank b where auth.uid() is not null order by md5(b.id::text||(now() at time zone 'UTC')::date::text) limit 5
$$;
create function pulse_internal.quiz_answer(p_question integer,p_choice integer) returns jsonb language plpgsql security definer set search_path='' as $$
declare me uuid:=auth.uid(); today date:=(now() at time zone 'UTC')::date; good boolean;
begin
 if me is null or p_choice is null or p_choice not between 0 and 3 or not exists(select 1 from pulse_internal.quiz_questions() q where q.id=p_question and not q.answered) then return null; end if;
 select (correct=p_choice) into good from pulse_internal.quiz_bank where id=p_question;
 insert into public.pulse_quiz_attempts(user_id,round,question_id,correct) values(me,today,p_question,good) on conflict do nothing;
 if not found then return null; end if;
 return jsonb_build_object('correct',good);
end $$;
create function pulse_internal.quiz_board() returns table(user_id uuid,display_name text,score bigint,answered bigint) language sql stable security definer set search_path='' as $$
 select a.user_id,coalesce(p.display_name,p.username,'مشارك'),count(*) filter(where a.correct),count(*)
 from public.pulse_quiz_attempts a join public.profiles p on p.id=a.user_id
 where auth.uid() is not null and a.round=(now() at time zone 'UTC')::date and not p.is_private_account
 group by a.user_id,p.display_name,p.username order by count(*) filter(where a.correct) desc,a.user_id limit 100
$$;
revoke all on function pulse_internal.quiz_questions(),pulse_internal.quiz_answer(integer,integer),pulse_internal.quiz_board() from public,anon,authenticated;
grant execute on function pulse_internal.quiz_questions(),pulse_internal.quiz_answer(integer,integer),pulse_internal.quiz_board() to authenticated;
create function public.pulse_quiz_questions() returns table(id integer,question text,options text[],answered boolean) language sql stable security invoker set search_path='' as $$ select * from pulse_internal.quiz_questions() $$;
create function public.pulse_quiz_answer(p_question integer,p_choice integer) returns jsonb language sql security invoker set search_path='' as $$select pulse_internal.quiz_answer(p_question,p_choice)$$;
create function public.pulse_quiz_board() returns table(user_id uuid,display_name text,score bigint,answered bigint) language sql stable security invoker set search_path='' as $$select * from pulse_internal.quiz_board()$$;
revoke all on function public.pulse_quiz_questions(),public.pulse_quiz_answer(integer,integer),public.pulse_quiz_board() from public,anon,authenticated;
grant execute on function public.pulse_quiz_questions(),public.pulse_quiz_answer(integer,integer),public.pulse_quiz_board() to authenticated;
