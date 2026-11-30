-- Production has the 2025 rate twice, as '0.7' and '0.70'. The primary key includes the rate text,
-- so it allowed both. Keep '0.70', the form the IRS rate check reports.
DELETE FROM travel.irs_mileage_rate
WHERE start_date = '2025-01-01'
  AND end_date = '2025-12-31'
  AND rate = '0.7'
  AND EXISTS (SELECT 1
              FROM travel.irs_mileage_rate
              WHERE start_date = '2025-01-01'
                AND end_date = '2025-12-31'
                AND rate = '0.70');

-- At most one rate applies on any day, so a lookup by date can't pick between two. Adding a rate
-- without ending the one before it now fails, instead of leaving two rates for the same days.
ALTER TABLE travel.irs_mileage_rate
    ADD CONSTRAINT irs_mileage_rate_no_overlap
        EXCLUDE USING gist (daterange(start_date, end_date, '[]') WITH &&);
