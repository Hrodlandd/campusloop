DO $$
DECLARE
    constraint_name TEXT;
BEGIN
    FOR constraint_name IN
        SELECT conname
        FROM pg_constraint
        WHERE conrelid = to_regclass('exchange_requests')
          AND contype = 'c'
          AND pg_get_constraintdef(oid) ILIKE '%status%'
    LOOP
        EXECUTE format('ALTER TABLE exchange_requests DROP CONSTRAINT %I', constraint_name);
    END LOOP;

    ALTER TABLE exchange_requests
        ADD CONSTRAINT exchange_requests_status_check
        CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'COMPLETED', 'CANCELLED'));
END $$;
