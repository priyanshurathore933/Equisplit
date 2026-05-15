CREATE DATABASE IF NOT EXISTS equisplit;
USE equisplit;

DROP TABLE IF EXISTS expenses;

CREATE TABLE expenses (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    amount      INT          NOT NULL,
    description VARCHAR(255) NOT NULL,
    category    VARCHAR(100) NOT NULL,
    friend      VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO expenses (amount, description, category, friend) VALUES
(1200, 'Monthly Rent',       'Rent',   'Alice'),
(450,  'Groceries',          'Food',   'Bob'),
(320,  'Electricity Bill',   'Others', 'Charlie'),
(650,  'Weekend Trip',       'Travel', 'Alice'),
(200,  'Dinner Out',         'Food',   'Bob'),
(900,  'Laptop Repair',      'Others', 'Charlie'),
(500,  'Fuel',               'Travel', 'Alice'),
(1200, 'Monthly Rent',       'Rent',   'Bob'),
(480,  'Groceries',          'Food',   'Charlie'),
(750,  'Flight Tickets',     'Travel', 'Alice'),
(85,   'Streaming Services', 'Others', 'Bob'),
(310,  'Water & Gas Bill',   'Others', 'Charlie'),
(180,  'Lunch',              'Food',   'Alice'),
(420,  'Car Insurance',      'Travel', 'Bob'),
(95,   'Online Course',      'Others', 'Charlie'),
(1200, 'Monthly Rent',       'Rent',   'Alice'),
(460,  'Groceries',          'Food',   'Bob'),
(700,  'Hotel Stay',         'Travel', 'Charlie'),
(150,  'Medicines',          'Others', 'Alice'),
(230,  'Restaurant',         'Food',   'Bob');

SELECT 'Database ready!' AS status;
SELECT COUNT(*) AS total_rows FROM expenses;
