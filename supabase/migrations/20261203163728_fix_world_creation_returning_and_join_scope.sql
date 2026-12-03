-- The newly inserted row is not yet visible to the STABLE lookup in INSERT RETURNING.
-- Authorize its owner directly, retaining existing member/invite/public read rules.
alter policy nexa_worlds_read on public.nexa_worlds
using (owner_id = (select auth.uid()) or nexa_internal.world_access(id));
-- Correlate the ban check with the requested world instead of every world.
alter policy nexa_world_members_join on public.nexa_world_members
with check (user_id=(select auth.uid()) and role='MEMBER' and exists(
 select 1 from public.nexa_worlds w where w.id=nexa_world_members.world_id and w.privacy in ('PUBLIC_LISTED','PUBLIC_UNLISTED')
) and not exists(
 select 1 from public.nexa_world_bans b where b.world_id=nexa_world_members.world_id and b.user_id=(select auth.uid())
));