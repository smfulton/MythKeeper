-- The dashboard's checklist for new people: true once it is finished or skipped.
alter table app_user add column first_steps_hidden boolean not null default false;

-- Whoever has an account already knows their way around; Settings can bring it back.
update app_user set first_steps_hidden = true;
