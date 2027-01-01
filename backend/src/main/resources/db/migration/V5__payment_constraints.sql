-- V5: database-level guards behind the payment logic. V1-V4 are never edited.
-- Stock can never go negative, and an order can have at most one payment row (a refund updates that row).
alter table book add constraint ck_book_stock_non_negative check (stock >= 0);
alter table payment add constraint uk_payment_order unique (order_id);
