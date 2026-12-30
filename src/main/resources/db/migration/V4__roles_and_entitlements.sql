-- V4: user roles (CUSTOMER / ADMIN) and members-only categories (browse by entitlement). V1-V3 are never edited.
alter table users add column role varchar(255) not null default 'CUSTOMER' check (role in ('CUSTOMER','ADMIN'));
alter table category add column members_only boolean not null default false;
