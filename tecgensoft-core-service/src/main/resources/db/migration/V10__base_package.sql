-- A base package's features and limits are merged into every subscription of the same product.
ALTER TABLE packages ADD COLUMN IF NOT EXISTS is_base BOOLEAN NOT NULL DEFAULT FALSE;

-- At most one base package per product.
CREATE UNIQUE INDEX IF NOT EXISTS uk_packages_one_base_per_product
    ON packages(product) WHERE is_base;
