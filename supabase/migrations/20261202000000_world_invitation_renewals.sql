drop policy if exists world_invitation_renew on public.nexa_world_invitations;
create policy world_invitation_renew on public.nexa_world_invitations for update to authenticated
 using(nexa_internal.world_moderator(world_id))
 with check(nexa_internal.world_moderator(world_id)
   and invited_by=(select auth.uid())
   and status='PENDING');
drop policy if exists world_requests_resubmit on public.nexa_world_requests;
create policy world_requests_resubmit on public.nexa_world_requests for update to authenticated
 using(user_id=(select auth.uid()))
 with check(user_id=(select auth.uid()) and status='PENDING'
   and nexa_internal.world_is_private(world_id)
   and not exists(select 1 from public.nexa_world_bans b
                  where b.world_id=world_id and b.user_id=(select auth.uid())));
