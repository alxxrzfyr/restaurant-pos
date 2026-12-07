CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_nocase ON users (LOWER(username));
CREATE UNIQUE INDEX IF NOT EXISTS idx_categories_name_nocase ON categories (LOWER(name));
CREATE UNIQUE INDEX IF NOT EXISTS idx_menu_items_name_nocase ON menu_items (LOWER(name));
