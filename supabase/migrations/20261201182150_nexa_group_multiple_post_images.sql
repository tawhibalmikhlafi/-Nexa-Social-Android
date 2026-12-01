-- Keep all references durable; render temporary signed URLs only after permission checks.
alter table public.group_posts add column if not exists media_urls text[] not null default '{}';
comment on column public.group_posts.media_urls is 'Durable private group-media object references, authorized using signed URLs at read time';
