-- Fulfillment Supabase Schema (Postgres + PostgREST)
-- Run this in your Supabase project's SQL Editor to enable real multi-user
-- Study Focus Groups and the Active Users / Contacts Leaderboard.

create extension if not exists "pgcrypto";

create table if not exists public.fulfillment_users (
    user_id text primary key,
    display_name text not null default 'You',
    phone_hash text not null default '',
    focus_minutes_today integer not null default 0,
    screen_minutes_today integer not null default 0,
    focus_streak_days integer not null default 0,
    is_focusing_now boolean not null default false,
    current_status_label text not null default 'Ready',
    is_active_user boolean not null default true,
    last_active_date text not null,
    updated_at timestamptz not null default now()
);

create index if not exists idx_fulfillment_users_active_date
    on public.fulfillment_users (is_active_user, last_active_date);

create index if not exists idx_fulfillment_users_phone_hash
    on public.fulfillment_users (phone_hash)
    where phone_hash <> '';

create table if not exists public.study_groups (
    id uuid primary key default gen_random_uuid(),
    name text not null,
    subject text not null default 'Focused Study',
    invite_code text not null unique,
    daily_goal_minutes integer not null default 120,
    created_by text not null,
    created_at timestamptz not null default now()
);

create table if not exists public.study_group_members (
    group_id uuid not null references public.study_groups(id) on delete cascade,
    user_id text not null,
    display_name text not null,
    phone_hash text not null default '',
    invite_status text not null default 'JOINED',
    today_focus_minutes integer not null default 0,
    today_screen_minutes integer not null default 0,
    is_focusing_now boolean not null default false,
    joined_at timestamptz not null default now(),
    primary key (group_id, user_id)
);

create index if not exists idx_study_group_members_user
    on public.study_group_members (user_id);

-- Enable Row Level Security (open policies for anon-key prototyping;
-- tighten with Supabase Auth JWT claims before public Play Store launch).
alter table public.fulfillment_users enable row level security;
alter table public.study_groups enable row level security;
alter table public.study_group_members enable row level security;

drop policy if exists "fulfillment_users_all" on public.fulfillment_users;
create policy "fulfillment_users_all" on public.fulfillment_users
    for all to anon, authenticated using (true) with check (true);

drop policy if exists "study_groups_all" on public.study_groups;
create policy "study_groups_all" on public.study_groups
    for all to anon, authenticated using (true) with check (true);

drop policy if exists "study_group_members_all" on public.study_group_members;
create policy "study_group_members_all" on public.study_group_members
    for all to anon, authenticated using (true) with check (true);
