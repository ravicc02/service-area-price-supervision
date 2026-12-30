-- 演示种子数据（与后端 Seed.java 启动种子一致，幂等：已存在不重复）
-- 实际种子由后端启动时自动写入（含 BCrypt 账号、当日任务、预置 R1/R2 工单），
-- 本文件为同一批主数据的 SQL 镜像，供 MySQL 手工核对/导入参考。
-- 账号：admin/Admin@123、regulator/Demo@123（华东）、regulator2/Demo@123（华南）、
--       store_north/Demo@123（临江北向店）、store_south/Demo@123（临江南向店）、
--       inspector/Demo@123（巡检员，分配临江两店）；密码哈希由后端生成，不在此写明文哈希。

INSERT IGNORE INTO regions (id, name) VALUES (1, '华东片区'), (2, '华南片区');
INSERT IGNORE INTO areas (id, region_id, name) VALUES (1, 1, '临江服务区'), (2, 2, '望海服务区');
INSERT IGNORE INTO stores (id, area_id, code, name, direction, manager, status) VALUES
  (1, 1, 'LJ-N', '临江北向店', 'NORTH', '张经理', 'ACTIVE'),
  (2, 1, 'LJ-S', '临江南向店', 'SOUTH', '李经理', 'ACTIVE'),
  (3, 2, 'WH-N', '望海北向店', 'NORTH', '王经理', 'ACTIVE'),
  (4, 2, 'WH-S', '望海南向店', 'SOUTH', '赵经理', 'ACTIVE');

INSERT IGNORE INTO skus (id, code, name, brand, spec, pack_qty, unit, category, barcode, status) VALUES
  (1,  'WATER-550',   '饮用水',   '清泉',   '550mL',       1,  '瓶', '饮料',   '6901001005501', 'ACTIVE'),
  (2,  'WATER-1500',  '饮用水',   '清泉',   '1.5L',        1,  '瓶', '饮料',   '6901001015002', 'ACTIVE'),
  (3,  'WATER-550-6', '饮用水',   '清泉',   '550mL六瓶装', 6,  '提', '饮料',   '6901001005506', 'ACTIVE'),
  (4,  'COLA-330',    '可乐',     '乐爽',   '330mL',       1,  '罐', '饮料',   '6901002003303', 'ACTIVE'),
  (5,  'TEA-500',     '冰红茶',   '茶语',   '500mL',       1,  '瓶', '饮料',   '6901003005004', 'ACTIVE'),
  (6,  'NOODLE-100',  '方便面',   '劲面',   '100g',        1,  '桶', '食品',   '6901004001005', 'ACTIVE'),
  (7,  'BISCUIT-200', '饼干',     '麦香',   '200g',        1,  '包', '食品',   '6901005002006', 'ACTIVE'),
  (8,  'BREAD-120',   '面包',     '烘焙坊', '120g',        1,  '个', '食品',   '6901006001207', 'ACTIVE'),
  (9,  'MILK-250',    '纯牛奶',   '牧场',   '250mL',       1,  '盒', '乳品',   '6901007002508', 'ACTIVE'),
  (10, 'COFFEE-240',  '咖啡饮料', '醇香',   '240mL',       1,  '罐', '饮料',   '6901008002409', 'ACTIVE'),
  (11, 'TISSUE-10',   '纸巾',     '柔洁',   '10包',        10, '提', '日用品', '6901009001010', 'ACTIVE'),
  (12, 'GUM-40',      '口香糖',   '清新',   '40g',         1,  '瓶', '食品',   '6901010004011', 'ACTIVE'),
  (13, 'CHOC-60',     '巧克力',   '可可屋', '60g',         1,  '块', '食品',   '6901011006012', 'ACTIVE'),
  (14, 'SAUSAGE-60',  '火腿肠',   '肉香',   '60g',         1,  '根', '食品',   '6901012006013', 'ACTIVE');

-- 监管清单：临江北向店全 14 个 SKU，临江南向店/望海北向店前 10 个，望海南向店前 8 个，
-- valid_from 为启动日往前 30 天、valid_to 为空（后端种子按当日日期生成，此处用 CURDATE 表达）。
INSERT IGNORE INTO supervision_list (store_id, sku_id, valid_from, valid_to, status)
  SELECT 1, id, DATE_SUB(CURDATE(), INTERVAL 30 DAY), NULL, 'ACTIVE' FROM skus;
INSERT IGNORE INTO supervision_list (store_id, sku_id, valid_from, valid_to, status)
  SELECT 2, id, DATE_SUB(CURDATE(), INTERVAL 30 DAY), NULL, 'ACTIVE' FROM skus WHERE id <= 10;
INSERT IGNORE INTO supervision_list (store_id, sku_id, valid_from, valid_to, status)
  SELECT 3, id, DATE_SUB(CURDATE(), INTERVAL 30 DAY), NULL, 'ACTIVE' FROM skus WHERE id <= 10;
INSERT IGNORE INTO supervision_list (store_id, sku_id, valid_from, valid_to, status)
  SELECT 4, id, DATE_SUB(CURDATE(), INTERVAL 30 DAY), NULL, 'ACTIVE' FROM skus WHERE id <= 8;

-- 参考价（上浮比例为小数，0.20 = 20%）：华东 550mL 饮用水 2.00 元；巧克力华东故意不设，演示待补基准
INSERT IGNORE INTO price_rules (region_id, sku_id, reference_price, uplift_ratio, source, sampled_on, valid_from, valid_to, status, created_at) VALUES
  (1, 1,  2.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 2,  3.50,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 3,  9.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 4,  3.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 5,  3.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 6,  4.50,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 7,  6.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 8,  5.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 9,  3.50,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 10, 5.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 11, 12.00, 0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 12, 8.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (1, 14, 2.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (2, 1,  2.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (2, 4,  3.00,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW()),
  (2, 6,  4.50,  0.20, '模拟对照超市采价', DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 365 DAY), 'PUBLISHED', NOW());

-- 当日任务、预置报送（临江北向店饮用水 550mL 报 2.50 触发 R1）与预置巡检
-- （价签 2.50 / 小票 2.80 触发 R2）由后端启动时按业务日生成，requestId 固定为
-- seed-report-<业务日> / seed-inspection-<业务日> 防重复，此处不写死日期。
