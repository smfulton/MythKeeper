-- Who made an invite, for "Sean invited you". Older ones, and those of a deleted account, don't say.
alter table campaign_invite add column created_by bigint references app_user (id) on delete set null;
create index idx_campaign_invite_created_by on campaign_invite (created_by);

-- The invite whose QR code the table screen shows.
alter table table_screen add column invite_id bigint references campaign_invite (id) on delete set null;
create index idx_table_screen_invite on table_screen (invite_id);
