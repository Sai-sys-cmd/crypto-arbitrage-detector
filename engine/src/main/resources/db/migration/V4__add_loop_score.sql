-- the model's chance that the loop survives, empty if it didn't answer before the delay was over
alter table loops add column score double precision;
