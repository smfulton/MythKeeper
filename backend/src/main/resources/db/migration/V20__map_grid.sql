-- A square grid per map; grid_cell NULL = no grid. Cell and offsets are in pixels of the picture.
ALTER TABLE campaign_map
    ADD COLUMN grid_cell DOUBLE PRECISION,
    ADD COLUMN grid_offset_x DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN grid_offset_y DOUBLE PRECISION NOT NULL DEFAULT 0,
    ADD COLUMN grid_visible BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN grid_snap BOOLEAN NOT NULL DEFAULT TRUE,
    -- What one square stands for, such as 5 ft.
    ADD COLUMN grid_distance DOUBLE PRECISION NOT NULL DEFAULT 5,
    ADD COLUMN grid_unit VARCHAR(10) NOT NULL DEFAULT 'ft',
    ADD COLUMN grid_diagonals VARCHAR(10) NOT NULL DEFAULT 'EQUAL';
