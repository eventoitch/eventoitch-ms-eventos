-- PostgreSQL (Supabase: SQL Editor). Ejecutar una vez, como administrador.
-- Cambia la contrasena antes de ejecutar y NO guardes la real en git.
CREATE ROLE ms_eventos LOGIN PASSWORD 'CAMBIAR_ESTA_CONTRASENA';
GRANT ms_eventos TO CURRENT_USER;
-- Esquema propio: este usuario no tiene permisos sobre los de otros servicios.
CREATE SCHEMA IF NOT EXISTS eventos AUTHORIZATION ms_eventos;
