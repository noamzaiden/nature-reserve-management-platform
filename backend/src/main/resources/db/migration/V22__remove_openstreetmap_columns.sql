-- V7 added these columns for an OpenStreetMap lookup that was later replaced by the built-in reserve catalog.
-- No code writes to them, so they are empty in every database.

DROP INDEX IF EXISTS reserves_osm_source_uk;

ALTER TABLE reserves
    DROP COLUMN IF EXISTS osm_type,
    DROP COLUMN IF EXISTS osm_id;
