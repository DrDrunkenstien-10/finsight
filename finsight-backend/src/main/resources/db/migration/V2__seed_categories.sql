-- Default categories for India (CAT-2) and the two system categories (CAT-5).

INSERT INTO category (name, kind, is_system) VALUES
    ('Uncategorised', 'INCOME',  1),
    ('Uncategorised', 'EXPENSE', 1);

INSERT INTO category (name, kind) VALUES
    ('Salary',       'INCOME'),
    ('Business',     'INCOME'),
    ('Interest',     'INCOME'),
    ('Refunds',      'INCOME'),
    ('Gifts',        'INCOME'),
    ('Other income', 'INCOME');

INSERT INTO category (name, kind) VALUES
    ('Rent',               'EXPENSE'),
    ('Groceries',          'EXPENSE'),
    ('Dining out',         'EXPENSE'),
    ('Fuel',               'EXPENSE'),
    ('Transport',          'EXPENSE'),
    ('Utilities',          'EXPENSE'),
    ('Mobile & internet',  'EXPENSE'),
    ('DTH',                'EXPENSE'),
    ('EMI',                'EXPENSE'),
    ('Insurance',          'EXPENSE'),
    ('Medical',            'EXPENSE'),
    ('Education',          'EXPENSE'),
    ('Shopping',           'EXPENSE'),
    ('Entertainment',      'EXPENSE'),
    ('Travel',             'EXPENSE'),
    ('Personal care',      'EXPENSE'),
    ('Household help',     'EXPENSE'),
    ('Donations',          'EXPENSE'),
    ('Fees & charges',     'EXPENSE'),
    ('Other',              'EXPENSE');
