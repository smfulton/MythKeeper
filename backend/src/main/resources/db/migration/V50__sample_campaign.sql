-- The ready-made campaign to look around in. It doesn't count as a first campaign of one's own.
alter table campaign add column sample boolean not null default false;
