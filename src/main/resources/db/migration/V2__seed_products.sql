-- Demo products, so the shop and the partner's "External supplier products" section are not empty.
insert into products (name, description, price, category, stock) values
    ('USB-C Charger 65W',          'Fast charger for laptops and phones',        129.99, 'Electronics', 25),
    ('Wireless Mouse',             'Silent clicks, 18 months battery life',       79.50, 'Electronics', 40),
    ('Mechanical Keyboard',        'Brown switches, Polish layout',              349.00, 'Electronics', 12),
    ('Java Programming Textbook',  'Covers Java 21, records and streams',          89.00, 'Books',        8),
    ('SQL in 10 Minutes',          'Short practical guide to SQL queries',         59.90, 'Books',       15),
    ('Vistula Notebook A5',        'Dotted paper, 120 pages',                      14.99, 'Stationery', 100);
