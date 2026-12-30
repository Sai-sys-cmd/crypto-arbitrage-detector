-- what the book looked like when the loop was found, empty for loops saved before this
alter table loop_trades
    add column best_level_usd double precision,
    add column depth_usd double precision,
    add column imbalance double precision,
    add column spread double precision,
    add column volatility double precision,
    add column price_age_ms bigint,
    add column recent_move double precision;
