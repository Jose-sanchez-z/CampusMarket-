-- =====================================================================
-- CampusMarket - Migración V7 · Foto opcional de perfil
-- PostgreSQL 13+ · Compatible con Flyway.
-- =====================================================================
ALTER TABLE usuarios ADD COLUMN foto_perfil VARCHAR(500);
COMMENT ON COLUMN usuarios.foto_perfil IS 'Nombre de archivo local o URL https de Cloudinary de la foto de perfil. NULL = sin foto.';
