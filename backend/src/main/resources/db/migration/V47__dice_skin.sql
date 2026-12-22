-- How a user's dice look when they roll on a table screen. All null: the look everyone starts with.
alter table app_user add column dice_style varchar(20);
alter table app_user add column dice_color varchar(7);
alter table app_user add column dice_numbers varchar(7);
