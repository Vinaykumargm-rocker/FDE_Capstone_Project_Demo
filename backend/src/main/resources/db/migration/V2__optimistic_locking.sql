-- V2: optimistic-lock version columns so concurrent payments cannot double-spend gift points or pay one order twice.
alter table users add column version bigint not null default 0;
alter table orders add column version bigint not null default 0;
