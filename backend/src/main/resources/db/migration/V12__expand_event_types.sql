ALTER TABLE events DROP CONSTRAINT events_type_chk;

ALTER TABLE events
    ADD CONSTRAINT events_type_chk CHECK (type IN (
        'FIRE',
        'BLOCKAGE',
        'FLOOD',
        'ROCKFALL',
        'MEDICAL',
        'WILDLIFE',
        'DAMAGED_FACILITY',
        'POLLUTION',
        'VANDALISM',
        'OTHER'
    ));
