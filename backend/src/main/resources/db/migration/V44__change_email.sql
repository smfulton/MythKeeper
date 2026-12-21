-- Changing the address: the code goes to the new one, which replaces app_user.email once it is typed in.
-- NULL: the code confirms the address the account has.
ALTER TABLE email_code ADD COLUMN new_email VARCHAR(255);
