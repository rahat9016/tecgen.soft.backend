-- Optional, ordered package images: JSON array of storage object keys (public/packages/images/...).
ALTER TABLE packages
    ADD COLUMN IF NOT EXISTS images JSONB NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(images) = 'array');
