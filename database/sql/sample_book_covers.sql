-- Adds cover images to the 50 sample books in a database that already has them
-- (for example the Supabase database used by the deployed app).
-- The images are served by the app from backend/src/main/resources/static/images/covers/<isbn>.jpg.
-- Only books without a cover are changed, so a cover uploaded by a manager is kept.
-- Safe to run more than once.
--   psql -h <host> -U <user> -d <database> -f database/sql/sample_book_covers.sql
-- or paste it into the Supabase SQL Editor.

BEGIN;
SET LOCAL search_path TO bookstore;

UPDATE book b
SET cover_image_url = '/images/covers/' || b.isbn || '.jpg',
    updated_at = now()
FROM (VALUES
    ('978-604-2-25496-0'),
    ('978-604-2-14735-4'),
    ('978-604-2-25808-1'),
    ('978-604-2-10670-2'),
    ('978-604-2-10669-6'),
    ('978-604-2-13809-3'),
    ('978-604-2-42282-6'),
    ('978-604-2-42281-9'),
    ('978-604-2-31149-6'),
    ('978-604-2-42170-6'),
    ('978-604-2-39983-8'),
    ('978-604-2-24747-4'),
    ('978-604-2-37886-4'),
    ('978-604-2-42572-8'),
    ('978-604-2-31254-7'),
    ('978-604-2-24743-6'),
    ('978-604-2-24745-0'),
    ('978-604-2-35413-4'),
    ('978-604-2-28221-5'),
    ('978-604-2-35422-6'),
    ('978-604-2-22157-3'),
    ('978-604-2-42432-5'),
    ('978-604-2-01107-5'),
    ('978-604-2-37187-2'),
    ('978-604-2-31196-0'),
    ('978-604-2-37996-0'),
    ('978-604-2-41828-7'),
    ('978-604-2-35455-4'),
    ('978-604-2-08423-9'),
    ('978-604-2-42429-5'),
    ('978-604-2-41846-1'),
    ('978-604-2-41849-2'),
    ('978-604-2-41848-5'),
    ('978-604-2-24784-9'),
    ('978-604-2-41823-2'),
    ('978-604-2-36257-3'),
    ('978-604-2-03481-4'),
    ('978-604-2-23305-7'),
    ('978-604-2-03488-3'),
    ('978-604-2-26365-8'),
    ('978-604-2-36841-4'),
    ('978-604-2-36835-3'),
    ('978-604-2-03328-2'),
    ('978-604-2-37051-6'),
    ('978-604-2-42085-3'),
    ('978-604-2-25065-8'),
    ('978-604-2-05497-3'),
    ('978-604-2-39521-2'),
    ('978-604-2-33225-5'),
    ('978-604-2-26038-1')
) AS c(isbn)
WHERE b.isbn = c.isbn
  AND b.cover_image_url IS NULL;

COMMIT;
