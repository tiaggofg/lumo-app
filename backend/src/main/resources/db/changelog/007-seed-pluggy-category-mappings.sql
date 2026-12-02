--liquibase formatted sql

--changeset lumo:007-seed-pluggy-category-mappings
INSERT INTO pluggy_categories (id, description, description_translated, parent_id) VALUES
    ('01000000', 'Income', 'Receitas', NULL),
    ('01010000', 'Salary', 'Salário', '01000000'),
    ('01060000', 'Reimbursement', 'Reembolso', '01000000'),
    ('05000000', 'Transfers', 'Transferências', NULL),
    ('05070000', 'Credit card payment', 'Pagamento de cartão de crédito', '05000000'),
    ('07000000', 'Housing', 'Moradia', NULL),
    ('07010000', 'Rent', 'Aluguel', '07000000'),
    ('07020000', 'Utilities', 'Contas Básicas', '07000000'),
    ('10000000', 'Food', 'Alimentação', NULL),
    ('10010000', 'Groceries', 'Supermercados', '10000000'),
    ('10020000', 'Eating out', 'Restaurantes e Bares', '10000000'),
    ('11000000', 'Transportation', 'Transporte', NULL),
    ('11010000', 'Taxi and ride-hailing', 'Táxi e Transporte por App', '11000000'),
    ('11030000', 'Fuel', 'Combustível', '11000000'),
    ('12000000', 'Healthcare', 'Saúde', NULL),
    ('12010000', 'Pharmacy', 'Farmácia', '12000000'),
    ('13000000', 'Education', 'Educação', NULL),
    ('14000000', 'Entertainment', 'Lazer e Entretenimento', NULL),
    ('14010000', 'Streaming', 'Streaming e Assinaturas', '14000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO pluggy_category_mappings (pluggy_category_id, lumo_category_id)
SELECT mapping.pluggy_category_id, mapping.lumo_category_id
FROM (
    VALUES
        ('01010000', '10000000-0000-0000-0000-000000000010'::UUID), -- Salário
        ('01060000', '10000000-0000-0000-0000-000000000013'::UUID), -- Reembolso / Rateio
        ('05070000', '10000000-0000-0000-0000-000000000003'::UUID), -- Cartão de Crédito
        ('07000000', '10000000-0000-0000-0000-000000000001'::UUID), -- Moradia
        ('07010000', '10000000-0000-0000-0000-000000000001'::UUID), -- Moradia
        ('07020000', '10000000-0000-0000-0000-000000000002'::UUID), -- Contas Básicas
        ('10000000', '10000000-0000-0000-0000-000000000006'::UUID), -- Alimentação
        ('10010000', '10000000-0000-0000-0000-000000000006'::UUID), -- Alimentação
        ('10020000', '10000000-0000-0000-0000-000000000006'::UUID), -- Alimentação
        ('11000000', '10000000-0000-0000-0000-000000000007'::UUID), -- Transporte
        ('11010000', '10000000-0000-0000-0000-000000000007'::UUID), -- Transporte
        ('11030000', '10000000-0000-0000-0000-000000000007'::UUID), -- Transporte
        ('12000000', '10000000-0000-0000-0000-000000000004'::UUID), -- Saúde
        ('12010000', '10000000-0000-0000-0000-000000000004'::UUID), -- Saúde
        ('13000000', '10000000-0000-0000-0000-000000000005'::UUID), -- Educação
        ('14000000', '10000000-0000-0000-0000-000000000008'::UUID), -- Lazer
        ('14010000', '10000000-0000-0000-0000-000000000008'::UUID)  -- Lazer
) AS mapping(pluggy_category_id, lumo_category_id)
WHERE EXISTS (SELECT 1 FROM categories c WHERE c.id = mapping.lumo_category_id)
ON CONFLICT (pluggy_category_id) DO NOTHING;
