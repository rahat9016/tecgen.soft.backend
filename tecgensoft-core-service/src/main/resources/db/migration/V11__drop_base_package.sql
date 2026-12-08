-- Package features now come from the product (PackageFeatureCode), so the base-package merge from V10 is unused.
DROP INDEX IF EXISTS uk_packages_one_base_per_product;
ALTER TABLE packages DROP COLUMN IF EXISTS is_base;
