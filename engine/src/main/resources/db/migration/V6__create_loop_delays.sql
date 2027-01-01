-- the same loop after other delays than the 300 ms one, only replays fill this in
create table loop_delays (
    loop_id bigint not null references loops (id),
    delay_ms int not null,

    -- a bit longer than the delay, prices are only checked every 20 ms
    waited_ms int not null,

    -- empty if one of the trades couldn't be filled
    profit_before_fees double precision,
    profit_after_fees double precision,

    primary key (loop_id, delay_ms)
);
