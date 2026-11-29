-- Hız: eksik indeksler
create index if not exists member_reads_user_idx on public.member_reads(user_id);
create index if not exists conversations_created_by_idx on public.conversations(created_by);
create index if not exists read_receipt_allow_allowed_idx on public.read_receipt_allow(allowed_id);

-- "Senin için" özetleri (sunucuda önbellek; yalnızca ai fonksiyonu yazar)
create table if not exists public.digests (
  user_id uuid not null references auth.users(id) on delete cascade,
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  upto timestamptz not null,
  unread int not null default 0,
  data jsonb not null,
  created_at timestamptz not null default now(),
  primary key (user_id, conversation_id)
);
create index if not exists digests_conv_idx on public.digests(conversation_id);
alter table public.digests enable row level security;
create policy "kendi özetlerini gör" on public.digests for select to authenticated using (user_id = (select auth.uid()));
create policy "kendi özetini sil" on public.digests for delete to authenticated using (user_id = (select auth.uid()));
