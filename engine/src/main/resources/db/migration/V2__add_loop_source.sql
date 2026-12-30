-- live or replay
alter table loops add column source text not null default 'live';
alter table loops alter column source drop default;
