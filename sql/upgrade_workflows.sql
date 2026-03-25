USE food_delivery_admin;

ALTER TABLE restaurant_applications
    ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(255) NULL AFTER review_date;

CREATE TABLE IF NOT EXISTS restaurant_sales (
    sale_id DECIMAL(8,0) NOT NULL PRIMARY KEY,
    restaurant_id DECIMAL(6,0) NOT NULL,
    sale_date DATE NOT NULL,
    sale_amount DECIMAL(10,2) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (restaurant_id) REFERENCES restaurants(restaurant_id) ON DELETE CASCADE
);

INSERT INTO restaurant_sales (sale_id, restaurant_id, sale_date, sale_amount)
SELECT 700001, 300001, '2026-04-05', 25000.00
WHERE NOT EXISTS (SELECT 1 FROM restaurant_sales WHERE sale_id = 700001);

INSERT INTO restaurant_sales (sale_id, restaurant_id, sale_date, sale_amount)
SELECT 700002, 300001, '2026-04-11', 18000.00
WHERE NOT EXISTS (SELECT 1 FROM restaurant_sales WHERE sale_id = 700002);

INSERT INTO restaurant_sales (sale_id, restaurant_id, sale_date, sale_amount)
SELECT 700003, 300001, '2026-04-19', 32000.00
WHERE NOT EXISTS (SELECT 1 FROM restaurant_sales WHERE sale_id = 700003);

INSERT INTO restaurant_sales (sale_id, restaurant_id, sale_date, sale_amount)
SELECT 700004, 300001, '2026-03-08', 14500.00
WHERE NOT EXISTS (SELECT 1 FROM restaurant_sales WHERE sale_id = 700004);
