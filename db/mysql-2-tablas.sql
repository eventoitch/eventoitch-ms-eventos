-- Tablas de ms-eventos (MySQL / MariaDB / TiDB). Ejecutar despues de mysql-1-usuario.sql.
-- Generado de las entidades.
USE eventosITCH;

CREATE TABLE `evento` (
  `idEvento` bigint(20) NOT NULL AUTO_INCREMENT,
  `categoriaId` bigint(20) NOT NULL,
  `ciclo` varchar(6) DEFAULT NULL,
  `cupoMaximo` int(11) NOT NULL,
  `descripcion` varchar(1000) DEFAULT NULL,
  `esAlAireLibre` bit(1) NOT NULL,
  `estado` enum('CAMBIO_UBICACION','CANCELADO','EN_RIESGO','FINALIZADO','MANTENIDO','PROGRAMADO','REPROGRAMADO') NOT NULL,
  `estatus` int(11) NOT NULL,
  `organizadorId` bigint(20) NOT NULL,
  `porcentajeAsistenciaMinimo` int(11) DEFAULT NULL,
  `titulo` varchar(255) NOT NULL,
  PRIMARY KEY (`idEvento`)
) DEFAULT CHARSET=utf8mb4;
