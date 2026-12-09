-- Gives travel.irs_mileage_rate every IRS business mileage rate from 2018 through 2026-07-01.
-- Rates are from https://www.irs.gov/tax-professionals/standard-mileage-rates and match production
-- as of 2026-11-30, where this migration changes nothing.
--
-- A database built from migrations alone had only 2018 and 2024, both open-ended to 2999-12-31:
-- the 2019-2023 and 2025-2026 rates were added in production by the old GSA scraper, never by a migration.

CREATE TEMPORARY TABLE irs_business_rate (
    start_date date NOT NULL,
    end_date date NOT NULL,
    rate text NOT NULL
) ON COMMIT DROP;

INSERT INTO irs_business_rate (start_date, end_date, rate)
VALUES ('2018-01-01', '2018-12-31', '0.545'),
       ('2019-01-01', '2019-12-31', '0.58'),
       ('2020-01-01', '2020-12-31', '0.575'),
       ('2021-01-01', '2021-12-31', '0.56'),
       ('2022-01-01', '2022-06-30', '0.585'),
       ('2022-07-01', '2022-12-31', '0.625'),
       ('2023-01-01', '2023-12-31', '0.655'),
       ('2024-01-01', '2024-12-31', '0.67'),
       ('2025-01-01', '2025-12-31', '0.70'),
       ('2026-01-01', '2026-06-30', '0.725'),
       ('2026-07-01', '2999-12-31', '0.76');

-- End a stored rate that runs past the end of its IRS period. This only ever shortens a rate, so it
-- can't reopen one that a later migration has ended.
UPDATE travel.irs_mileage_rate stored
SET end_date = irs.end_date
FROM irs_business_rate irs
WHERE stored.start_date = irs.start_date
  AND stored.end_date > irs.end_date;

-- Add each rate that has no stored row with its start date. It ends the day before the next stored
-- rate starts, if that comes first, so a later rate stored before this runs (2027, say) doesn't overlap it.
INSERT INTO travel.irs_mileage_rate (start_date, end_date, rate)
SELECT irs.start_date,
       LEAST(irs.end_date, (SELECT min(later.start_date) - 1
                            FROM travel.irs_mileage_rate later
                            WHERE later.start_date > irs.start_date)),
       irs.rate
FROM irs_business_rate irs
WHERE NOT EXISTS (SELECT 1 FROM travel.irs_mileage_rate stored WHERE stored.start_date = irs.start_date);
