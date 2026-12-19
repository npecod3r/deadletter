create table deliveries (
    id uuid primary key,
    destination varchar(200) not null,
    idempotency_key varchar(128) not null,
    payload text not null,
    status varchar(16) not null,
    attempts integer not null default 0,
    created_at timestamptz not null,
    next_attempt_at timestamptz not null,
    delivered_at timestamptz,
    lock_owner varchar(160),
    locked_until timestamptz,
    constraint uq_delivery_idempotency unique (destination, idempotency_key),
    constraint ck_delivery_status check (status in ('PENDING', 'DELIVERED', 'DEAD'))
);
create index idx_delivery_due on deliveries(status, next_attempt_at);

create table delivery_attempts (
    id bigserial primary key,
    delivery_id uuid not null references deliveries(id),
    attempt_number integer not null,
    attempted_at timestamptz not null,
    succeeded boolean not null,
    response_code integer,
    failure varchar(1000),
    constraint uq_attempt_number unique (delivery_id, attempt_number)
);
