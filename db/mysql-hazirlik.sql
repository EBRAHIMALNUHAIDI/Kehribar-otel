-- Optional. The application creates the database and its tables by itself
-- when the MySQL user is allowed to. Run this only if you prefer a separate user.
CREATE DATABASE IF NOT EXISTS kehribar_otel CHARACTER SET utf8mb4 COLLATE utf8mb4_turkish_ci;

CREATE USER IF NOT EXISTS 'kehribar'@'localhost' IDENTIFIED BY 'BURAYA_SIFRENIZI_YAZIN';
GRANT ALL PRIVILEGES ON kehribar_otel.* TO 'kehribar'@'localhost';

-- Start again with fresh sample data (deletes every reservation):
-- DROP DATABASE kehribar_otel;
