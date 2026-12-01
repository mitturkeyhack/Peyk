-- İletildi (çift gri tik): karşı tarafın telefonu mesajı aldı
create table if not exists public.member_deliveries (
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  last_delivered_at timestamptz not null default '1970-01-01 00:00:00+00',
  primary key (conversation_id, user_id)
);
alter table public.member_deliveries enable row level security;
create policy "iletildi bilgisi üyelere görünür" on public.member_deliveries
  for select using (is_member(conversation_id));
alter table public.member_deliveries replica identity full;
alter publication supabase_realtime add table public.member_deliveries;

create or replace function public.mark_delivered(conv uuid default null)
returns void language sql security definer set search_path = public as $$
  insert into member_deliveries (conversation_id, user_id, last_delivered_at)
  select cm.conversation_id, auth.uid(), now() from conversation_members cm
  where cm.user_id = auth.uid() and (conv is null or cm.conversation_id = conv)
  on conflict (conversation_id, user_id) do update set last_delivered_at = excluded.last_delivered_at
  where member_deliveries.last_delivered_at < excluded.last_delivered_at - interval '1 second';
$$;
revoke all on function public.mark_delivered(uuid) from public, anon;
grant execute on function public.mark_delivered(uuid) to authenticated;

create or replace function public.mark_read(conv uuid)
returns void language sql security definer set search_path = public as $$
  insert into member_reads (conversation_id, user_id, last_read_at)
  select conv, auth.uid(), now() where is_member(conv)
  on conflict (conversation_id, user_id) do update set last_read_at = excluded.last_read_at;
  insert into member_deliveries (conversation_id, user_id, last_delivered_at)
  select conv, auth.uid(), now() where is_member(conv)
  on conflict (conversation_id, user_id) do update set last_delivered_at = excluded.last_delivered_at;
$$;

-- Arama: aranan telefon çalmaya başlayınca (Aranıyor → Çalıyor)
alter table public.calls add column if not exists rang_at timestamptz;
create or replace function public.mark_call_ringing(call uuid)
returns void language sql security definer set search_path = public as $$
  update calls set rang_at = now()
  where id = call and rang_at is null and status = 'ringing'
    and started_by is distinct from auth.uid() and is_member(conversation_id);
$$;
revoke all on function public.mark_call_ringing(uuid) from public, anon;
grant execute on function public.mark_call_ringing(uuid) to authenticated;
