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

## Producción

| Dato | Valor |
|---|---|
| URL | `https://eventoitch-ms-eventos.onrender.com` |
| Estado | [`/actuator/health`](https://eventoitch-ms-eventos.onrender.com/actuator/health) |
| Plataforma | Render (plan Free) |
| Docker | **Docker** (`Dockerfile` y `render.yaml`) |
| Publicación | Render construye la imagen desde GitHub (Blueprint en la rama `main`). |
| Base de datos | TiDB Cloud, `eventosITCH`, con usuario propio (solo `SELECT`, `INSERT`, `UPDATE`, `DELETE`) y `DDL_AUTO=validate` |
| Registro en Eureka | Activo (`EUREKA_ENABLED=true`, `hostName` público, `securePort` 443). Se registra como `MS-EVENTOS` en el servidor del equipo. |
| Mantener despierto | Workflow `.github/workflows/keepalive.yml`: pide `/actuator/health` cada 10 min para que Render no lo duerma. |

**Comprobado el 30-nov-2026:** `health` responde `UP`, sin token responde `401` y, con un token de prueba firmado con `JWT_SECRET`, las consultas leen la base de datos. También se comprobó en producción la llamada **Eventos → Agenda** con el token reenviado. No se han probado en producción las operaciones que crean o cambian datos.

**Pendiente:** Faltan las URL reales de **Categorías, Espacios y Notificaciones**: crear eventos y notificar todavía no funciona en producción.

El servicio se duerme tras 15 minutos sin tráfico; la primera petición puede tardar varios minutos. Antes de una demostración, abre `/actuator/health` con unos minutos de anticipación.

### URL de los servicios

| Servicio | Variable en este servicio | URL de producción |
|---|---|---|
| Eventos (este servicio) | — | `https://eventoitch-ms-eventos.onrender.com` |
| Agenda | `AGENDA_URL` | `https://eventoitch-agenda-bdbzbecrgbakejcn.belgiumcentral-01.azurewebsites.net` |
| Asistencia (consume Eventos) | — | `https://eventoitch-ms-asistencia.onrender.com` |
| Categorías | `CATEGORIAS_URL` | _Pendiente_ |
| Espacios | `ESPACIOS_URL` | _Pendiente_ |
| Inscripciones | `INSCRIPCIONES_URL` | `https://eventoitch-ms-inscripciones-production.up.railway.app` |
| Notificaciones | `NOTIFICACIONES_URL` | _Pendiente_ |
| Eureka (del equipo) | `EUREKA_URL` | `https://eventoitch-eureka-server.onrender.com/eureka/` (sin usuario ni contraseña) |
| API Gateway (del equipo) | — | _Pendiente_ |

Cuando se publique una URL pendiente:

1. Si tiene variable en este servicio, cámbiala en Render: el servicio → **Environment** → guardar y volver a desplegar. Va sin `/` al final. Mientras no exista, puede dejarse el valor provisional `http://pendiente.invalid`.
2. Para Eureka no basta la URL: sigue las variables de `.env.produccion.example` (`EUREKA_ENABLED=true` y las `EUREKA_INSTANCE_*`).
3. Comprueba `/actuator/health`, prueba la integración y anota la URL en esta tabla.

No escribas aquí contraseñas ni secretos (una URL de Eureka puede llevar usuario y contraseña: anótala sin ellos).

### Pruebas en Postman

La colección [`EventoITCH-eureka-produccion.postman_collection.json`](../eventoitch-docs/postman/EventoITCH-eureka-produccion.postman_collection.json) prueba Eureka (registro, estado `UP`, `hostName` que responde), la salud de Eventos y Asistencia, la seguridad (`401` sin token) y consultas GET con token. Solo lee datos. Importa también su environment (`EventoITCH-eureka-produccion.postman_environment.json`) y llena `eureka_user`, `eureka_password` y `token` ahí, no en la colección.

## Cómo se relaciona con los otros servicios

| Servicio | Para qué | Llamada | Si no responde |
|---|---|---|---|
| Agenda | Reservar, cambiar, liberar y consultar fechas y lugares | `/api/agenda/...` | Ver abajo |
| Categorías | Validar que la categoría exista y esté activa | `GET /api/categorias/{id}` | `503` |
| Espacios | Validar existencia, estado, capacidad y si es al aire libre | `GET /api/espacios/{id}` | `503` |
| Inscripciones | Saber a quién avisar | `GET /api/inscripciones/evento/{id}` (solo ORGANIZADOR o ADMINISTRADOR) | Solo se escribe en el log |
| Notificaciones | Avisar a cada inscrito cuando hay cambios | `GET /api/tipos-notificacion`, `POST /api/notificaciones` y `POST /api/notificaciones/{id}/enviar` | Solo se escribe en el log |

Comportamiento cuando falla Agenda:

- **Al consultar** un evento, se devuelve con `"agendas": null`. Una lista vacía `[]` significa que Agenda respondió y no hay programaciones.
- **Al reservar, reprogramar, cambiar de lugar o filtrar por lugar**, la petición falla. Se conserva el código de Agenda (por ejemplo `409` por traslape) o se responde `503`.
- **Al dar de baja, cancelar el evento completo o cambiar el título**, el cambio se guarda en Eventos aunque Agenda falle. Solo queda una advertencia en el log, así que Agenda puede quedar desactualizada.

Quién consume este servicio: **ms-asistencia** usa `GET /api/evento/{id}` y `GET /api/evento/buscar`. **ms-clima**, **ms-inscripciones** y **ms-constancias** usan la consulta por id; los dos últimos también `buscar?titulo=` y `GET /api/evento`.

Para que llegue el aviso, Notificaciones debe tener un tipo **activo que no requiera correo** (se prefiere el llamado `SISTEMA`). Se avisa uno por uno a los `INSCRITO`, con el token de quien tomó la decisión.

Los datos de Categorías y Espacios se guardan en caché 30 segundos. Un cambio en ellos puede tardar ese tiempo en notarse.

Las llamadas a otros servicios reenvían el header `Authorization` del usuario. El tiempo límite es de 3 segundos por defecto (en producción, 10 s para conectar y 60 s para leer).

## Autenticación

Los endpoints de `/api/evento` requieren un **access token** emitido por ms-autenticacion, salvo el
catálogo público (`GET /api/evento/buscar` y `GET /api/evento/{idEvento}`), que el front muestra sin sesión:

```
Authorization: Bearer <access_token>
```

- Firma HS256 con `JWT_SECRET`, que debe ser **igual en todos los servicios** y tener al menos 32 bytes.
- El claim `tipo` debe ser `ACCESS`. Los tokens `REFRESH` y `SERVICIO` se rechazan.
- El claim `rol` se carga como `ROLE_<rol>`. Crear, modificar y dar de baja eventos (`POST`, `PUT` y
  `DELETE` en `/api/evento/**`) es solo de `ORGANIZADOR` y `ADMINISTRADOR`; los demás roles reciben `403`.
- En `POST /api/evento/save`, un `ORGANIZADOR` siempre crea el evento a su nombre (`usuarioId` del token).
  Un `ADMINISTRADOR` puede mandar `organizadorId`; si no lo manda, queda a su nombre.

## Modelo

### Evento

| Campo | Tipo | Notas |
|---|---|---|
| `idEvento` | Long | Lo genera la BD |
| `titulo` | String | Máximo 255 |
| `descripcion` | String | Máximo 1000 |
| `ciclo` | String | `AAAA-1` o `AAAA-2`. Puede ser `null` en registros antiguos |
| `categoriaId` | Long | ID del servicio Categorías |
| `organizadorId` | Long | ID del servicio Usuarios. Al crear lo toma del token (ver Autenticación) |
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
| GET | `/api/evento` | Todos los eventos activos (igual que `buscar` sin filtros) | `200` |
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

Valida el espacio, el cupo y `esAlAireLibre`. Las fechas y horas siguen las mismas reglas que al crear el evento (no se aceptan fechas pasadas). Agenda valida el traslape.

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

- En `REPROGRAMAR`, son obligatorias `nuevaFechaInicio`, `nuevaHoraInicio` y `nuevaHoraFin`. Sin `nuevaFechaFin`, se conserva la duración en días. No se aceptan fechas pasadas.
- En `CAMBIAR_UBICACION`, se valida el cupo del espacio nuevo, pero no que coincida `esAlAireLibre`. Con una sola programación, ese campo toma el valor del espacio nuevo.
- Excepto con `MANTENER`, se intenta notificar a los inscritos.

### PUT `/api/evento/{idEvento}/finalizar`

Sin body. Cambia el estado a `FINALIZADO`. Después ya no se registra asistencia.

Solo se permite cuando ya terminaron **todas** las programaciones; si falta alguna o el evento no tiene, responde `409`. Si Agenda no responde, `503`.

## Errores

| Código | Causa habitual |
|---|---|
| `400` | Datos inválidos, fechas mal puestas, cupo excedido o falta `agendaId` |
| `401` | Falta el token, es inválido, expiró o no es `ACCESS` |
| `403` | El rol no puede crear, modificar ni dar de baja eventos |
| `404` | Evento, categoría, espacio o programación inexistente o inactivo |
| `409` | Evento duplicado, traslape de horario, o evento cancelado o finalizado |
| `503` | Un servicio necesario no responde |

Todos los errores usan el formato común: `timestamp`, `status`, `error`, `mensaje`, `ruta` y `detalles`. En los errores de validación del cuerpo, `detalles` lista `campo` y `mensaje`.

`GET /actuator/health` y `GET /actuator/info` no piden token.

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
| `INSCRIPCIONES_URL` | `http://localhost:8087` | URL de Inscripciones |
| `CATEGORIAS_URL` | vacío (usa Eureka) | URL de Categorías. Sin Eureka, hay que definirla |
| `ZONA_HORARIA` | `America/Mexico_City` | Para rechazar fechas pasadas |
| `EUREKA_ENABLED` | `false` | `true` para registrarse en Eureka |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | Servidor Eureka |
| `MI_IP` | `127.0.0.1` | IP con la que se registra (por ejemplo, la de Tailscale) |

`.env.example` solo es una referencia: Spring Boot **no carga `.env` automáticamente**. Exporta las variables en tu terminal o configúralas en tu IDE. No subas secretos al repositorio.

> **Eureka:** si una URL queda vacía, Feign busca `ms-agenda`, `categorias`, `ms-espacios`, `inscripciones` o `ms-notificaciones`, los nombres con que se registra cada servicio. Para eso, el servicio destino debe tener el cliente de Eureka. Los valores por defecto apuntan a `localhost`: para usar Eureka define la variable **vacía** (por ejemplo `AGENDA_URL=`).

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
  -e INSCRIPCIONES_URL='http://<host-inscripciones>:<puerto>' \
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

## Postman

| Archivo en `postman/` | Contenido |
|---|---|
| `ms-eventos.postman_collection.json` | Colección de este servicio |
| `ms-eventos-produccion.postman_environment.json` | Ambiente de producción, **sin secretos** |

1. En Postman: **Import** y elige los dos archivos.
2. Arriba a la derecha, selecciona el ambiente **ms-eventos Produccion** (si dice *No Environment*, nada funciona).
3. Pon el secreto del equipo en `jwt_secret` **solo como valor local**; no lo compartas ni lo sincronices. La colección firma un token de prueba de 15 minutos. Si ms-autenticacion te da un access token, ponlo en `token_manual`.
4. Clic derecho en una carpeta → **Run folder**.

Carpetas: 0. Salud; 1. Consultas (solo lectura; una de ellas hace que Eventos llame a Agenda); 2. Seguridad y errores (`401`, `404` y `400`); 3. MODIFICA DATOS DE PRODUCCION.

- La carpeta **MODIFICA DATOS DE PRODUCCION** está bloqueada mientras `permitir_cambios` sea `no`. Si pones `si`, envía las peticiones una por una: crean, cambian o dan de baja datos reales y, en Eventos, la cancelación puede enviar notificaciones.
- El token de prueba usa el rol de la variable `rol` (`ADMIN`). No prueba el inicio de sesión.
- Antes de subir cambios a la colección, revisa que el ambiente no tenga el secreto ni tokens.
- Para correr en local, cambia `eventos_url` por `http://localhost:8083`.

## Despliegue

Ver [DESPLIEGUE.md](DESPLIEGUE.md). Funciona con MySQL, MariaDB o TiDB (por defecto) y con PostgreSQL (`SPRING_PROFILES_ACTIVE=postgres`). Variables de hosting: [.env.produccion.example](.env.produccion.example). El puerto se toma de `PORT`; el SQL se imprime solo con `SHOW_SQL=true`.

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

- `DDL_AUTO` es `update` por defecto y modifica el esquema al arrancar; en producción usa `validate`.
