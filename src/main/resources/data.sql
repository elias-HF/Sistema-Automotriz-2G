-- Datos de prueba 2G Automotriz (se ejecuta después de schema.sql en cada arranque).

-- ===================== CLIENTES (10) =====================
INSERT INTO cliente (nombre, telefono, correo, codigo, dni, activo)
SELECT v.nombre, v.telefono, v.correo, v.codigo, v.dni, TRUE
FROM (VALUES
          ('Carlos Alberto Ramírez Torres', '987654321', 'carlos.ramirez@gmail.com',  'CLI-001', '45879632'),
          ('María Elena Quispe Huamán',     '956321478', 'maria.quispe@gmail.com',     'CLI-002', '70215489'),
          ('José Luis Fernández Rojas',     '912345678', 'jose.fernandez@gmail.com',   'CLI-003', '43125896'),
          ('Ana Lucía Paredes Castillo',    '945123789', 'ana.paredes@gmail.com',      'CLI-004', '72589634'),
          ('Luis Miguel Soto Vargas',       '998877665', 'luis.soto@gmail.com',        'CLI-005', '46327815'),
          ('Rosa Isabel Mendoza Flores',    '965874123', 'rosa.mendoza@gmail.com',     'CLI-006', '41258796'),
          ('Jorge Enrique Salazar Díaz',    '934567812', 'jorge.salazar@gmail.com',    'CLI-007', '47896321'),
          ('Patricia Gómez Ríos',           '921346587', 'patricia.gomez@gmail.com',   'CLI-008', '73214569'),
          ('Miguel Ángel Chávez Luna',      '987123456', 'miguel.chavez@gmail.com',    'CLI-009', '40789563'),
          ('Karen Johana Villanueva Cruz',  '976543210', 'karen.villanueva@gmail.com', 'CLI-010', '74125896')
     ) AS v(nombre, telefono, correo, codigo, dni)
WHERE NOT EXISTS (
    SELECT 1 FROM cliente c WHERE c.dni = v.dni OR c.codigo = v.codigo OR c.correo = v.correo
);

-- ===================== VEHÍCULOS (15) =====================
INSERT INTO vehiculo (anio_fabricacion, placa, kilometros, codigo, modelo, marca, activo, id_cliente)
SELECT v.anio, v.placa, v.km, v.codigo, v.modelo, v.marca, TRUE, c.id_cliente
FROM (VALUES
          (2018, 'ABC-123',  65000.00, 'VEH-001', 'Corolla',  'Toyota',     '45879632'),
          (2016, 'BCD-234',  98000.00, 'VEH-002', 'Accent',   'Hyundai',    '70215489'),
          (2019, 'CDE-345',  54000.00, 'VEH-003', 'Rio',      'Kia',        '43125896'),
          (2017, 'DEF-456',  87500.00, 'VEH-004', 'Sentra',   'Nissan',     '72589634'),
          (2015, 'EFG-567', 120000.00, 'VEH-005', 'Sail',     'Chevrolet',  '46327815'),
          (2020, 'FGH-678',  48000.00, 'VEH-006', 'Hilux',    'Toyota',     '41258796'),
          (2018, 'GHJ-789',  72000.00, 'VEH-007', 'Mazda 3',  'Mazda',      '47896321'),
          (2019, 'HJK-891',  39000.00, 'VEH-008', 'Swift',    'Suzuki',     '73214569'),
          (2014, 'JKL-912', 135000.00, 'VEH-009', 'Civic',    'Honda',      '40789563'),
          (2013, 'KLM-123', 150000.00, 'VEH-010', 'Gol',      'Volkswagen', '74125896'),
          (2021, 'LMN-234',  28000.00, 'VEH-011', 'Yaris',    'Toyota',     '45879632'),
          (2017, 'MNP-345',  91000.00, 'VEH-012', 'Tucson',   'Hyundai',    '70215489'),
          (2020, 'NPQ-456',  43000.00, 'VEH-013', 'Sportage', 'Kia',        '46327815'),
          (2016, 'PQR-567', 110000.00, 'VEH-014', 'Frontier', 'Nissan',     '47896321'),
          (2018, 'QRS-678',  83000.00, 'VEH-015', 'L200',     'Mitsubishi', '41258796')
     ) AS v(anio, placa, km, codigo, modelo, marca, dni_cliente)
         JOIN cliente c ON c.dni = v.dni_cliente
WHERE NOT EXISTS (
    SELECT 1 FROM vehiculo x WHERE x.placa = v.placa OR x.codigo = v.codigo
);

-- ===================== ARTÍCULOS (10) =====================
INSERT INTO articulo (nombre, descripcion, precio_por_defecto, stock, codigo, stock_minimo, activo, unidad_medida)
SELECT v.nombre, v.descripcion, v.precio, v.stock, v.codigo, v.minimo, TRUE, v.unidad
FROM (VALUES
          ('Aceite de motor 5W-30',          'Aceite sintético para motor a gasolina',           38.00, 60.00, 'ART-001', 15.00, 'L'),
          ('Filtro de aceite',               'Filtro de aceite para autos y camionetas',         25.00, 40.00, 'ART-002', 10.00, 'u'),
          ('Filtro de aire',                 'Filtro de aire del motor',                         35.00, 30.00, 'ART-003',  8.00, 'u'),
          ('Pastillas de freno delanteras',  'Juego de pastillas cerámicas delanteras',         120.00, 20.00, 'ART-004',  5.00, 'jgo'),
          ('Bujías de iridio',               'Bujía de iridio de larga duración',                28.00, 50.00, 'ART-005', 12.00, 'u'),
          ('Líquido de frenos DOT 4',        'Líquido de frenos de alto punto de ebullición',    30.00, 25.00, 'ART-006',  6.00, 'L'),
          ('Refrigerante concentrado',       'Refrigerante concentrado para radiador',           55.00, 18.00, 'ART-007',  5.00, 'gal'),
          ('Batería 12V 45Ah',               'Batería libre de mantenimiento 12V 45Ah',         380.00,  8.00, 'ART-008',  3.00, 'u'),
          ('Faja de distribución',           'Faja de distribución con tensor',                  95.00,  4.00, 'ART-009',  5.00, 'u'),
          ('Amortiguador delantero',         'Amortiguador hidráulico delantero',               210.00, 12.00, 'ART-010',  4.00, 'u')
     ) AS v(nombre, descripcion, precio, stock, codigo, minimo, unidad)
WHERE NOT EXISTS (
    SELECT 1 FROM articulo a WHERE a.nombre = v.nombre OR a.codigo = v.codigo
);

-- ===================== SERVICIOS (10) =====================
INSERT INTO servicio (nombre, descripcion, codigo, precio_por_defecto, activo, categoria)
SELECT v.nombre, v.descripcion, v.codigo, v.precio, TRUE, v.categoria
FROM (VALUES
          ('Cambio de aceite y filtro',        'Cambio de aceite de motor y filtro de aceite',        'SER-001',  80.00, 'MANTENIMIENTO'),
          ('Afinamiento de motor',             'Afinamiento completo del motor',                      'SER-002', 250.00, 'MOTOR'),
          ('Cambio de pastillas de freno',     'Reemplazo de pastillas de freno y revisión de discos','SER-003', 120.00, 'FRENOS Y SUSPENSION'),
          ('Alineamiento y balanceo',          'Alineamiento y balanceo de las cuatro llantas',       'SER-004',  90.00, 'FRENOS Y SUSPENSION'),
          ('Revisión del sistema eléctrico',   'Revisión de alternador, batería y cableado',          'SER-005', 100.00, 'ELECTRICIDAD'),
          ('Cambio de batería',                'Instalación de batería nueva con prueba de carga',    'SER-006',  40.00, 'ELECTRICIDAD'),
          ('Cambio de aceite de caja',         'Cambio de aceite de la caja de cambios',              'SER-007', 150.00, 'TRANSMISION'),
          ('Reparación de embrague',           'Cambio de kit de embrague y ajuste',                  'SER-008', 600.00, 'TRANSMISION'),
          ('Diagnóstico computarizado',        'Lectura de códigos de falla con escáner',             'SER-009',  70.00, 'DIAGNOSTICO Y OTROS'),
          ('Cambio de faja de distribución',   'Reemplazo de faja de distribución y tensor',          'SER-010', 350.00, 'MOTOR')
     ) AS v(nombre, descripcion, codigo, precio, categoria)
WHERE NOT EXISTS (
    SELECT 1 FROM servicio s WHERE s.nombre = v.nombre OR s.codigo = v.codigo
);