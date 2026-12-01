-- Realtime sends change hints only; actual message content is always fetched under JWT RLS.
do $realtime$
declare
    t text;
begin
    foreach t in array array['messages', 'conversations', 'message_reactions', 'message_stars', 'message_deletions']
    loop
        if to_regclass('public.' || t) is not null
           and not exists (
               select 1 from pg_publication_tables
               where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = t
           ) then
            execute format('alter publication supabase_realtime add table public.%I', t);
        end if;
    end loop;
end
$realtime$;
