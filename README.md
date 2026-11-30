# ms-eventos

Microservicio de **Eventos** de EventoITCH. Registra los eventos, controla su estado (programado, en riesgo, cancelado, etc.) y aplica la decisión del organizador.

**No guarda fechas, horas ni lugares.** Eso vive en [ms-agenda](https://github.com/eventoitch/eventoitch-ms-agenda). Eventos le pide las reservas a Agenda y las incluye en sus respuestas, en el campo `agendas`.

| Dato | Valor |
|---|---|
| Puerto | `8083` |
| `spring.application.name` | `ms-eventos` |
| Ruta base | `/api/evento` |
| Base de datos | `eventosITCH` (MySQL, MariaDB o TiDB) |
| Stack | Java 17, Spring Boot 4.1.1, Spring Cloud 2025.1.3, JPA, OpenFeign, Eureka |

## Cómo se relaciona con los otros servicios

| Servicio | Para qué | Llamada | Si no responde |
|---|---|---|---|
| Agenda | Reservar, cambiar, liberar y consultar fechas y lugares | `/api/agenda/...` | Ver abajo |
| Categorías | Validar que la categoría exista y esté activa | `GET /api/categorias/{id}` | `503` |
| Espacios | Validar existencia, estado, capacidad y si es al aire libre | `GET /api/espacios/{id}` | `503` |
| Notificaciones | Avisar a los inscritos cuando hay cambios | `POST /api/notificacion/evento` | Solo se escribe en el log |

Comportamiento cuando falla Agenda:

- **Al consultar** un evento, se devuelve con `"agendas": null`. Una lista vacía `[]` significa que Agenda respondió y no hay programaciones.
- **Al reservar, reprogramar, cambiar de lugar o filtrar por lugar**, la petición falla. Se conserva el código de Agenda (por ejemplo `409` por traslape) o se responde `503`.
- **Al dar de baja, cancelar el evento completo o cambiar el título**, el cambio se guarda en Eventos aunque Agenda falle. Solo queda una advertencia en el log, así que Agenda puede quedar desactualizada.

Quién consume este servicio: **ms-asistencia** usa `GET /api/evento/{id}` y `GET /api/evento/buscar`.

Los datos de Categorías y Espacios se guardan en caché 30 segundos. Un cambio en ellos puede tardar ese tiempo en notarse.

Las llamadas a otros servicios reenvían el header `Authorization` del usuario. Tienen 3 segundos de tiempo límite.

## Autenticación

Todos los endpoints de `/api/evento` requieren un **access token** emitido por ms-autenticacion:

```
Authorization: Bearer <access_token>
```

- Firma HS256 con `JWT_SECRET`, que debe ser **igual en todos los servicios** y tener al menos 32 bytes.
- El claim `tipo` debe ser `ACCESS`. Los tokens `REFRESH` y `SERVICIO` se rechazan.
- El claim `rol` se carga como `ROLE_<rol>`, pero **hoy ningún endpoint restringe por rol**. Cualquier usuario autenticado puede usar todos.

## Modelo

### Evento

| Campo | Tipo | Notas |
|---|---|---|
| `idEvento` | Long | Lo genera la BD |
| `titulo` | String | Máximo 255 |
| `descripcion` | String | Máximo 1000 |
| `ciclo` | String | `AAAA-1` o `AAAA-2`. Puede ser `null` en registros antiguos |
| `categoriaId` | Long | ID del servicio Categorías |
| `organizadorId` | Long | ID del servicio Usuarios. No se valida aquí |
| `cupoMaximo` | Integer | Mayor que 0 y dentro de la capacidad del espacio |
| `esAlAireLibre` | Boolean | Al crear o agregar una programación, debe coincidir con el espacio |
| `porcentajeAsistenciaMinimo` | Integer | De 1 a 100. Con `null`, Asistencia lo calcula según los días |
| `estado` | Enum | Ver la tabla de estados |
| `estatus` | Integer | `1` activo, `0` dado de baja (borrado lógico) |

### Estados

| Estado | Cómo se llega |
|---|---|
| `PROGRAMADO` | Al crear el evento |
| `EN_RIESGO` | `PUT /{id}/en-riesgo` (condiciones del clima) |
| `MANTENIDO` | Decisión `MANTENER` |
| `REPROGRAMADO` | Decisión `REPROGRAMAR` |
| `CAMBIO_UBICACION` | Decisión `CAMBIAR_UBICACION` |
| `CANCELADO` | Decisión `CANCELAR` |
| `FINALIZADO` | `PUT /{id}/finalizar` |

Un evento `CANCELADO` o `FINALIZADO` ya no se puede modificar (`409`). La excepción es la baja con `DELETE`.

## Endpoints

| Método | Ruta | Qué hace | Éxito |
|---|---|---|---|
| POST | `/api/evento/save` | Crea un evento y reserva sus programaciones | `201` |
| GET | `/api/evento/buscar` | Lista los eventos activos, con filtros opcionales | `200` |
| GET | `/api/evento/{idEvento}` | Consulta un evento | `200` |
| POST | `/api/evento/{idEvento}/programacion` | Agrega otra fecha o lugar | `201` |
| PUT | `/api/evento/{idEvento}` | Edita los datos descriptivos | `200` |
| DELETE | `/api/evento/{idEvento}` | Da de baja el evento y libera su agenda | `204` |
| PUT | `/api/evento/{idEvento}/en-riesgo` | Marca el evento en riesgo | `200` |
| PUT | `/api/evento/{idEvento}/decision` | Aplica la decisión del organizador | `200` |
| PUT | `/api/evento/{idEvento}/finalizar` | Finaliza el evento | `200` |

### POST `/api/evento/save`

```json
{
  "titulo": "Congreso de Sistemas",
  "descripcion": "Conferencias y talleres",
  "ciclo": "2026-2",
  "categoriaId": 1,
  "organizadorId": 10,
  "cupoMaximo": 100,
  "esAlAireLibre": false,
  "porcentajeAsistenciaMinimo": 75,
  "programaciones": [
    {
      "espacioId": 1,
      "fechaInicio": "2026-12-10",
      "fechaFin": "2026-12-12",
      "horaInicio": "09:00",
      "horaFin": "13:00"
    }
  ]
}
```

Son opcionales `descripcion`, `porcentajeAsistenciaMinimo` y `fechaFin` (sin ella, la programación dura un día). El horario se repite en cada día entre `fechaInicio` y `fechaFin`.

Reglas:

- `fechaInicio` no puede ser pasada, `fechaFin` no puede ser anterior y `horaFin` debe ser posterior a `horaInicio`.
- La categoría y los espacios deben existir y estar activos.
- `cupoMaximo` debe caber en cada espacio, y `esAlAireLibre` debe coincidir con cada uno.
- No puede haber dos eventos activos con el mismo título, organizador y ciclo (`409`). Para otra fecha o lugar, usa `/programacion`. En otro ciclo es un registro nuevo.
- Si existe uno **inactivo** con esa combinación, se reactiva y conserva su ID.
- Si Agenda rechaza una programación, se intentan liberar las ya reservadas y el evento queda inactivo.

Respuesta `201` (esta misma forma usan los demás endpoints que devuelven un evento):

```json
{
  "idEvento": 5,
  "titulo": "Congreso de Sistemas",
  "descripcion": "Conferencias y talleres",
  "categoriaId": 1,
  "organizadorId": 10,
  "cupoMaximo": 100,
  "esAlAireLibre": false,
  "estado": "PROGRAMADO",
  "estatus": 1,
  "porcentajeAsistenciaMinimo": 75,
  "ciclo": "2026-2",
  "agendas": [
    {
      "idAgenda": 8,
      "eventoId": 5,
      "tituloEvento": "Congreso de Sistemas",
      "espacioId": 1,
      "nombreEspacio": "Auditorio",
      "fechaInicio": "2026-12-10",
      "fechaFin": "2026-12-12",
      "horaInicio": "09:00:00",
      "horaFin": "13:00:00",
      "estadoDisponibilidad": "OCUPADO"
    }
  ]
}
```

### GET `/api/evento/buscar`

Todos los parámetros son opcionales y se combinan con AND. Sin parámetros, devuelve todos los eventos activos, ordenados por ID.

| Parámetro | Filtro |
|---|---|
| `id` | ID del evento |
| `titulo` | Parte del título, sin distinguir mayúsculas |
| `lugar` | Parte del nombre del espacio (consulta a Agenda) |
| `espacioId` | ID del espacio (consulta a Agenda) |
| `categoriaId` | ID de categoría |
| `organizadorId` | ID del organizador |
| `ciclo` | Por ejemplo `2026-2` |

```
GET /api/evento/buscar?ciclo=2026-2&titulo=congreso
```

### GET `/api/evento/{idEvento}`

Devuelve el evento con sus `agendas`. Responde `404` si no existe o está dado de baja.

### POST `/api/evento/{idEvento}/programacion`

```json
{
  "espacioId": 2,
  "fechaInicio": "2026-12-15",
  "horaInicio": "10:00",
  "horaFin": "12:00"
}
```

Valida el espacio, el cupo y `esAlAireLibre`. Agenda valida los rangos y el traslape. **Aquí no se rechazan fechas pasadas.**

### PUT `/api/evento/{idEvento}`

Solo se cambian los campos que se envían:

```json
{
  "titulo": "Congreso de Sistemas 2026",
  "descripcion": "Nueva descripción",
  "categoriaId": 2,
  "cupoMaximo": 80,
  "porcentajeAsistenciaMinimo": 70,
  "ciclo": "2026-2"
}
```

- El nuevo `cupoMaximo` debe caber en todos los espacios programados.
- Si cambia el título, también se intenta actualizar en Agenda.
- Las fechas y el lugar **no se cambian aquí**, sino con `/decision`.

### DELETE `/api/evento/{idEvento}`

Borrado lógico (`estatus = 0`). Intenta liberar todas las reservas en Agenda. No envía notificaciones.

### PUT `/api/evento/{idEvento}/en-riesgo`

Sin body. Cambia el estado a `EN_RIESGO`.

### PUT `/api/evento/{idEvento}/decision`

`accion` es obligatoria: `MANTENER`, `CAMBIAR_UBICACION`, `REPROGRAMAR` o `CANCELAR`. No se exige que el evento esté `EN_RIESGO`.

`agendaId` indica qué programación se afecta:

- Con una sola programación, es opcional.
- Con varias, es obligatorio para `CAMBIAR_UBICACION` y `REPROGRAMAR`.
- En `CANCELAR` sin `agendaId`, **se cancela el evento completo**. Con `agendaId`, se libera solo esa programación; el evento pasa a `CANCELADO` si era la única.

Ejemplos:

```json
{ "accion": "MANTENER" }
```

```json
{ "accion": "CAMBIAR_UBICACION", "agendaId": 8, "nuevoEspacioId": 3, "motivo": "Pronóstico de lluvia" }
```

```json
{
  "accion": "REPROGRAMAR",
  "agendaId": 8,
  "nuevaFechaInicio": "2026-12-20",
  "nuevaHoraInicio": "09:00",
  "nuevaHoraFin": "13:00",
  "motivo": "Mantenimiento del auditorio"
}
```

```json
{ "accion": "CANCELAR", "motivo": "Falta de ponentes" }
```

- En `REPROGRAMAR`, son obligatorias `nuevaFechaInicio`, `nuevaHoraInicio` y `nuevaHoraFin`. Sin `nuevaFechaFin`, se conserva la duración en días. **No se rechazan fechas pasadas.**
- En `CAMBIAR_UBICACION`, se valida el cupo del espacio nuevo, pero no que coincida `esAlAireLibre`. Con una sola programación, ese campo toma el valor del espacio nuevo.
- Excepto con `MANTENER`, se intenta notificar a los inscritos.

### PUT `/api/evento/{idEvento}/finalizar`

Sin body. Cambia el estado a `FINALIZADO`. Después ya no se registra asistencia.

## Errores

| Código | Causa habitual |
|---|---|
| `400` | Datos inválidos, fechas mal puestas, cupo excedido o falta `agendaId` |
| `401` | Falta el token, es inválido, expiró o no es `ACCESS` |
| `404` | Evento, categoría, espacio o programación inexistente o inactivo |
| `409` | Evento duplicado, traslape de horario, o evento cancelado o finalizado |
| `503` | Un servicio necesario no responde |

El formato **no es el mismo en todos los casos**. Los errores de seguridad (`401`, `403`) traen `timestamp`, `status`, `error`, `mensaje`, `ruta` y `detalles`. Los demás usan el formato de Spring Boot, donde el texto viene en `message`.

## Cómo ejecutarlo

### Requisitos

- JDK 17 (o Docker).
- Un servidor MySQL, MariaDB o TiDB. La base `eventosITCH` se crea sola si el usuario tiene permiso.
- Agenda, Categorías y Espacios activos para crear eventos.

### Variables de entorno

| Variable | Valor por defecto | Para qué |
|---|---|---|
| `JWT_SECRET` | **obligatoria** | Secreto compartido (32 bytes o más). Pídelo al equipo |
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | Base de datos |
| `DB_USER` / `DB_PASSWORD` | `root` / vacío | Credenciales |
| `DB_SSL_MODE` | `PREFERRED` | En TiDB Cloud, `VERIFY_IDENTITY` |
| `AGENDA_URL` | `http://localhost:8084` | URL de Agenda |
| `ESPACIOS_URL` | `http://localhost:8086` | URL de Espacios |
| `NOTIFICACIONES_URL` | `http://localhost:8091` | URL de Notificaciones |
| `CATEGORIAS_URL` | vacío (usa Eureka) | URL de Categorías. Sin Eureka, hay que definirla |
| `ZONA_HORARIA` | `America/Mexico_City` | Para rechazar fechas pasadas |
| `EUREKA_ENABLED` | `false` | `true` para registrarse en Eureka |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | Servidor Eureka |
| `MI_IP` | `127.0.0.1` | IP con la que se registra (por ejemplo, la de Tailscale) |

`.env.example` solo es una referencia: Spring Boot **no carga `.env` automáticamente**. Exporta las variables en tu terminal o configúralas en tu IDE. No subas secretos al repositorio.

> **Cuidado con Eureka:** si dejas vacía una URL, Feign busca el nombre `agenda`, `categorias`, `espacios` o `notificaciones`. El servicio destino debe estar registrado con ese mismo nombre. En el código actual, Agenda se registra como `ms-agenda`, que no coincide con `agenda`, así que conviene mantener `AGENDA_URL` definida.

### Con el wrapper de Maven

```bash
export JWT_SECRET='<secreto-del-equipo>'
export DB_PASSWORD='<tu-password>'
export CATEGORIAS_URL='http://localhost:8088'   # ajusta a donde corra Categorías
./mvnw spring-boot:run
```

En Windows se usa `mvnw.cmd`.

### Con Docker

```bash
docker build -t eventoitch/ms-eventos .
export JWT_SECRET='<secreto-del-equipo>' DB_HOST='<host>' DB_PORT='<puerto>' DB_USER='<usuario>' DB_PASSWORD='<password>'
docker run --rm -p 8083:8083 \
  -e JWT_SECRET -e DB_HOST -e DB_PORT -e DB_USER -e DB_PASSWORD \
  -e AGENDA_URL='http://<host-agenda>:8084' \
  -e ESPACIOS_URL='http://<host-espacios>:8086' \
  -e CATEGORIAS_URL='http://<host-categorias>:8088' \
  -e NOTIFICACIONES_URL='http://<host-notificaciones>:8091' \
  eventoitch/ms-eventos
```

Dentro del contenedor, `localhost` es el propio contenedor. Usa la IP o el nombre real de cada servidor.

### Pruebas

```bash
./mvnw test
```

### Probar un endpoint

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8083/api/evento/buscar
```

## Estructura del código

Dentro de `src/main/java/com/eventoitch/eventos/`:

| Paquete | Contenido |
|---|---|
| `controller` | Endpoints REST |
| `service` | Reglas de negocio (`EventoServiceImpl`) |
| `repository`, `entity` | Persistencia y filtros |
| `dto`, `mapper` | Datos de entrada y salida |
| `client` | Clientes Feign hacia otros servicios |
| `security` | Validación del JWT |
| `config`, `exception`, `util` | Configuración, errores de seguridad y caché |

## Notas

- `CategoriasDbConfig`, `CategoriaDbRepository` y las variables `CATEGORIAS_DB_*` permiten leer la BD de Categorías, pero **el flujo actual no los usa**. La categoría se valida por HTTP. El comentario en `application.properties` está desactualizado.
- `ddl-auto=update` modifica el esquema al arrancar y `show-sql=true` imprime las consultas. Revisa ambos si usas una BD compartida.
