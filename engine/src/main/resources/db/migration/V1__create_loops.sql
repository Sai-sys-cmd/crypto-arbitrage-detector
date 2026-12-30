create table loops (
    id bigint generated always as identity primary key,
    path text not null,
    found_at timestamptz not null,
    profit_before_fees double precision not null,
    profit_after_fees double precision not null,
    finished_at timestamptz not null,

    -- empty if one of the trades couldn't be filled
    delayed_profit_before_fees double precision,
    delayed_profit_after_fees double precision,

    survived boolean not null
);

create index loops_found_at on loops (found_at);

create table loop_trades (
    loop_id bigint not null references loops (id),
    position int not null,
    exchange text not null,
    sold text not null,
    bought text not null,
    rate_before_fee double precision not null,
    rate_after_fee double precision not null,
    primary key (loop_id, position)
);
