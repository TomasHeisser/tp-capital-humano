# Capit@l Humano

[![CI](https://github.com/TomasHeisser/tp-capital-humano/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/TomasHeisser/tp-capital-humano/actions/workflows/ci.yml)

Sistema web de evaluación de candidatos por competencias para la consultora de RR.HH. Capit@l Humano.
Trabajo práctico de **Diseño de Sistemas** y **Desarrollo de Software** – UTN FRSF, 2026 – **Grupo 32**.

Integrantes: Tomás Heisser, Luciano Cano, Thiago Aguirre, Estanislao Gallo y Joaquín Collomb.

---

## Contenido del repositorio

| Carpeta | Qué hay |
| --- | --- |
| `api/` | Backend: Java 25 + Spring Boot (API REST, gestores, DAO, JPA, seguridad con JWT, LDAP embebido) |
| `frontend/` | Frontend: Next.js (App Router) + TypeScript + Tailwind CSS |
| `db/` | `schema.sql` (creación de tablas), `seed.sql` (datos de prueba) y `candidatos.csv` (archivo de ejemplo para importar candidatos) |
| `docs/diagramas/` | Diagramas de clases, secuencia, entidad-relación y despliegue (SVG + código PlantUML / draw.io) |
| `docker-compose.yml` | Base PostgreSQL 16 para correr local |

Arquitectura: **Pantalla (Next.js) → Controller (REST) → Gestor (reglas de negocio) → DAO (EntityManager) → PostgreSQL**.
Los controllers solo traducen HTTP ↔ DTO; los gestores reciben y devuelven DTO y marcan las transacciones.

---

## Requisitos

| Programa | Versión | Para qué | Cómo comprobarlo |
| --- | --- | --- | --- |
| Git | cualquiera | Bajar el repositorio | `git --version` |
| Java (JDK) | 25 (Temurin) | Backend | `java -version` (tiene que decir 25) |
| Node.js | 20.9 o más nueva (con npm) | Frontend | `node -v` |
| Docker Desktop | 4.x o superior | Base de datos y tests de integración | `docker compose version` (muestra la versión de Compose, por ejemplo v2.x o v5.x) |

No hace falta instalar Maven (`mvnw` / `mvnw.cmd` lo baja solo), ni PostgreSQL (lo levanta Docker), ni tener una
clave de Gemini (sin clave se usa un asistente simulado).

**En Windows, antes de empezar:**

- **Java:** en el instalador de Temurin tildar *Set JAVA_HOME variable* (viene destildado). Sin `JAVA_HOME`,
  `mvnw.cmd` no arranca. Si Java ya estaba instalado sin esa opción, volver a correr el instalador y tildarla.
- **Node.js:** en el instalador, en la pantalla *Tools for Native Modules*, dejar destildada la casilla *Automatically
  install the necessary tools* (instala Chocolatey, Python y Build Tools, que el proyecto no necesita).
- **Terminal:** después de instalar Java y Node.js, cerrar y volver a abrir PowerShell o cmd para que tomen el `PATH` y
  el `JAVA_HOME` nuevos.
- **Docker Desktop:** la primera vez pide activar WSL 2 y reiniciar. Si al abrirlo aparece *Virtualization is disabled
  in firmware*, hay que entrar a la BIOS/UEFI, activar la virtualización por hardware (*Intel VT-x* / *Intel
  Virtualization Technology* en Intel, o *SVM Mode* / *AMD-V* en AMD) y reiniciar. Antes de cada `docker compose`,
  Docker Desktop tiene que estar abierto (la ballena en la barra de tareas, quieta).
- **PowerShell:** si `npm` responde que *la ejecución de scripts está deshabilitada*, correr una sola vez
  `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` (o usar `npm.cmd` en lugar de `npm`, o la terminal cmd).
- **Carpeta:** clonar en una ruta corta y fuera de OneDrive (por ejemplo `C:\dev`). OneDrive puede bloquear archivos de
  `node_modules` y `target` mientras se instalan o compilan.
- **Firewall:** la primera vez que arranca el backend, Windows pregunta si Java puede usar la red: elegir *Permitir*.

---

## Cómo correrlo

```powershell
git clone https://github.com/TomasHeisser/tp-capital-humano.git
cd tp-capital-humano
```

La versión entregada está en la rama `main` (etiqueta `v2.0`). Hacen falta **tres terminales abiertas al mismo tiempo**,
una para cada parte, en este orden. Los comandos de cada terminal arrancan desde la carpeta del repositorio.

### 1. Base de datos (terminal 1)

```powershell
docker compose up -d --wait
```

Termina cuando dice `Container capitalhumano-db Healthy`. Levanta PostgreSQL 16 en el puerto **5433** (base
`capitalhumano`, usuario y contraseña `capitalhumano`, solo para correr local) y la primera vez carga `db/schema.sql` y
`db/seed.sql`. La primera vez también baja la imagen de PostgreSQL, así que tarda un poco más.

**Volver a cargar el seed** (por ejemplo antes de una presentación):

```powershell
docker compose down -v
docker compose up -d --wait
```

Algunas fechas del seed se calculan desde el momento en que se carga la base, así que hay cuestionarios que vencen solos:
MARTÍNEZ (en proceso) pasa a INCOMPLETO a los 100 minutos de cargar la base (empezó 20 minutos antes y tiene 120 de
tiempo máximo), y LÓPEZ y DÍAZ (activos) pasan a SIN CONTESTAR a los 6 días. La tarea que los cierra corre cada 5
minutos. Si un candidato del seed ya no puede entrar, recargar la base.

**Sin Docker:** crear la base y el usuario en un PostgreSQL 16 propio y correr los scripts en orden (`createuser`, `createdb`
y `psql` están en la carpeta `bin` de PostgreSQL, que tiene que estar en el `PATH`):

```bash
createuser -U postgres -P capitalhumano          # primero pide la contraseña nueva (capitalhumano), después la de postgres
createdb -U postgres -O capitalhumano capitalhumano
psql -U capitalhumano -d capitalhumano -f db/schema.sql
psql -U capitalhumano -d capitalhumano -f db/seed.sql
```

`postgres` es el usuario administrador que crea el instalador de PostgreSQL (con la contraseña que se eligió al
instalarlo). Los dos scripts declaran que están en UTF-8, así que las tildes y la Ñ se cargan bien aunque la consola de
Windows use otra codificación.

Si ese PostgreSQL usa el puerto 5432, agregar en `api/.env` la línea `DB_URL=jdbc:postgresql://localhost:5432/capitalhumano`.
Sin Docker los tests de integración se saltean (ver [Tests](#tests)).

### 2. Backend (terminal 2)

Windows (PowerShell o cmd):

```powershell
cd api
copy .env.example .env
.\mvnw.cmd spring-boot:run
```

Linux o Mac:

```bash
cd api
cp .env.example .env
./mvnw spring-boot:run
```

La primera vez `mvnw` baja Maven y las dependencias (unos minutos, hace falta internet). Está listo cuando el log
muestra `Asistente de IA: simulado` y después `Started CapitalHumanoApplication`. Se corta con Ctrl+C.

- API en `http://localhost:8080` y Swagger en `http://localhost:8080/swagger-ui.html`.
- El `.env` se puede dejar como viene. El backend lo busca en `api/` (o en `api/.env` si se corre desde la raíz o desde
  un IDE abierto en la raíz); en cualquier otra carpeta no lo encuentra y usa el asistente simulado. No se sube al repo.
- Variables de `api/.env`:
  - `GEMINI_API_KEY`: clave de Google Gemini para "Generar con IA". Si queda vacía se usa el asistente simulado.
  - `IA_GEMINI_MODELO`: modelo de Gemini (si no está, se usa `gemini-3.8-flash`, el del nivel gratuito).
  - `IA_PROVEEDOR=simulado`: fuerza el asistente simulado aunque haya clave.
  - `JWT_SECRET`: secreto para firmar los tokens; si queda vacío se usa uno de desarrollo. El token dura 8 horas.
  - Al arrancar, el log dice qué asistente se está usando: `Asistente de IA: simulado` o `Asistente de IA: Gemini (<modelo>)`.
- El LDAP de la organización es un servidor embebido (puerto 8389) que se carga de `api/src/main/resources/directorio.ldif`.
- Los parámetros del cuestionario (instrucciones, 5 preguntas por bloque, 120 minutos de tiempo máximo, 7 días de vigencia
  y 5 accesos) están en `api/src/main/resources/application.properties`.

### 3. Frontend (terminal 3)

```powershell
cd frontend
npm ci
npm run dev
```

`npm ci` instala exactamente las versiones de `package-lock.json` (sin modificarlo). Está listo cuando dice `Ready`; la
primera vez que se abre cada pantalla tarda unos segundos en compilarse. Para correrlo como en producción:
`npm run build` y después `npm run start`. Se corta con Ctrl+C.

Abrir **http://localhost:3000** (con `localhost`; con `127.0.0.1` el navegador bloquea las llamadas a la API). La URL de
la API está en `frontend/.env.development` (`NEXT_PUBLIC_API_URL`); con `npm run build` se toma de `frontend/.env.production`
si existe y, si no, es `http://localhost:8080`.

### 4. Comprobar que anda

1. En `http://localhost:3000` dejar marcado *Ingresar como usuario consultor*, **Continuar**, usuario `JPEREZ` y
   contraseña `jperez2026`: aparece la pantalla principal con el menú de la izquierda.
2. **Salir**, elegir *Realizar cuestionario*: DNI `40111222`, clave `T6Q9D2LM`. Aparecen las instrucciones del cuestionario.
3. `http://localhost:8080/swagger-ui.html` muestra los grupos de CU001 a CU028 (CU033 está con las preguntas; ver [Probar desde Swagger](#probar-desde-swagger)).
4. Sin navegador, desde PowerShell: `Invoke-RestMethod -Method Post http://localhost:8080/api/auth/login -ContentType 'application/json' -Body '{"tipoAcceso":"CONSULTOR","usuario":"JPEREZ","contrasenia":"jperez2026"}'`
   devuelve el `token`, `rol` CONSULTOR y `nombreUsuario` JPEREZ.

### Puertos

| Puerto | Qué | Si ya está ocupado |
| --- | --- | --- |
| 5433 | PostgreSQL (Docker) | Cambiar `"5433:5432"` en `docker-compose.yml` por otro puerto y agregar en `api/.env`: `DB_URL=jdbc:postgresql://localhost:<puerto>/capitalhumano` |
| 8080 | API (backend) | Agregar en `api/.env`: `server.port=<puerto>`, y cambiar el puerto en `NEXT_PUBLIC_API_URL` de `frontend/.env.development` (lo lee `npm run dev`). Para `npm run build` + `npm run start`, crear `frontend/.env.production` con esa misma línea antes de `npm run build` (la URL queda fija al compilar) |
| 8389 | LDAP embebido | Agregar en `api/.env`: `spring.ldap.embedded.port=<puerto>` |
| 3000 | Frontend | Si Next arranca solo en otro puerto (3001), el navegador bloquea la API (CORS) y al iniciar sesión da error de conexión. Liberar el 3000, o correr `npm run dev -- -p <puerto>` y agregar en `api/.env`: `cors.origenes=http://localhost:<puerto>` |

### Si algo falla

| Mensaje | Qué hacer |
| --- | --- |
| `JAVA_HOME not found`, o `java`, `node` o `npm` no se reconoce | Instalar Java 25 tildando *Set JAVA_HOME variable* y abrir una terminal nueva. Si `node` o `npm` no se reconocen recién instalados, también se resuelve cerrando y abriendo una terminal nueva. |
| `Virtualization is disabled in firmware` (al abrir Docker Desktop) | Activar la virtualización en la BIOS/UEFI (*Intel VT-x* o *SVM Mode* / *AMD-V*) y reiniciar. |
| `error during connect` / `Cannot connect to the Docker daemon` | Abrir Docker Desktop y esperar que termine de arrancar. |
| `The container name "/capitalhumano-db" is already in use` | Otra copia del repo ya creó el contenedor. Bajarlo desde esa carpeta (`docker compose down`) o borrarlo con `docker rm -f capitalhumano-db` (los datos de esa copia quedan en su volumen). |
| `port is already allocated` o `Port 8080 was already in use` | Ver la tabla de puertos. |
| El backend no arranca: `Connection to localhost:5433 refused` | La base no está levantada: paso 1. |
| Al iniciar sesión dice que no se pudo conectar | El backend está apagado, o se entró con `127.0.0.1` o por un puerto distinto de 3000 (ver Puertos). |
| Un candidato del seed no puede ingresar | Su cuestionario venció: recargar la base (`docker compose down -v` y `up -d --wait`). |
| Tildes raras en el log de la consola de Windows | Es solo la consola: correr `chcp 65001` antes de arrancar el backend. |

### Apagar todo

Ctrl+C en las terminales del backend y del frontend, y `docker compose down` (la base queda guardada) o
`docker compose down -v` (la borra; la próxima vez se carga el seed de nuevo).

---

## Tests

Windows: `.\mvnw.cmd verify` · Linux o Mac: `./mvnw verify` (desde `api/`).

- **Unitarios** (JUnit 5 + Mockito, sin base ni LDAP).
- **De integración de los DAO** (clases `*IT`, con Testcontainers): levantan un PostgreSQL 16 descartable con
  `db/schema.sql` y `db/seed.sql` (no tocan la base del docker-compose) y prueban las consultas de verdad: búsquedas,
  consultas por estado del cuestionario, repetidos y restricciones. Necesitan Docker andando; **sin Docker se saltean**
  (Maven muestra `Skipped`) y la compilación termina bien igual.
- **Cobertura:** JaCoCo controla que `GestorCuestionario`, `GestorPreguntas` y `GestorReportes` tengan **al menos 80% de
  cobertura de líneas** (si no, la compilación falla). El reporte queda en `api/target/site/jacoco/index.html`.

La CI de GitHub Actions (`.github/workflows/ci.yml`, el distintivo de arriba) corre `./mvnw verify` (con los tests de
integración, porque GitHub trae Docker) y `npm ci` + `npm run lint` + `npm run build` en cada pull request y en cada push a `develop` y `main`.

---

## Usuarios de prueba

Solo para correr local (vienen en el LDAP embebido y en el seed).

**Consultores** (Ingresar como usuario consultor):

| Usuario | Contraseña |
| --- | --- |
| `JPEREZ` | `jperez2026` |
| `MGARCIA` | `mgarcia2026` |

**Candidatos** (Realizar cuestionario):

| Candidato | Documento | Clave | Estado del cuestionario |
| --- | --- | --- | --- |
| LÓPEZ, CAMILA | DNI 40111222 | `T6Q9D2LM` | Activo (DEV-JR-01) |
| DÍAZ, JULIETA | DNI 38222333 | `R8V3K5NW` | Activo (DEV-JR-01) |
| MARTÍNEZ, DIEGO | DNI 28765432 | `M4X7P2QA` | En proceso, bloque 1 respondido (AF-03) |
| BENÍTEZ, CARLA | DNI 37555666 | `B3N7C5KD` | Sin contestar: no puede ingresar |

El seed también trae cuestionarios completos (GÓMEZ, SÁNCHEZ, FERNÁNDEZ) e incompletos (RODRÍGUEZ) para los reportes, y
candidatos sin evaluaciones (ACOSTA, PEREYRA, ROMERO) para evaluar en CU025. El puesto QA-04 no tiene evaluaciones y
LP-02 pide COMUNICACIÓN, que no se puede evaluar (tiene un solo factor con una sola pregunta).

### Archivo de ejemplo para importar candidatos (CU006)

`db/candidatos.csv`: columnas separadas por `;` con encabezado (Nro candidato; Apellido; Nombre; Nro documento; Tipo
documento; Fecha de nacimiento `aaaa-mm-dd`; Género `H`/`M`; Nacionalidad; Email; Escolaridad; Eliminado `True`/`False`).
Tiene 17 filas: 12 candidatos nuevos (1013 a 1025), 3 actualizaciones (ACOSTA, PEREYRA y ROMERO), la baja de MOLINA
ANDRÉS (1012, que está en el seed solo para esto) y la fila 9 con una fecha inválida. Con la base recién cargada da
"Creados: 12, actualizados: 3, eliminados: 1, filas con error: 1".

- La clave es el nro de candidato: si no existe se crea, si existe se actualiza y con `Eliminado = True` se da de baja
  (baja lógica). Si vuelve con `False`, se reactiva.
- Cada fila válida cuenta en una sola de las tres cantidades: una fila con `Eliminado = True` cuenta como eliminado
  aunque el candidato ya estuviera dado de baja (conserva la fecha de baja que tenía). Así creados + actualizados +
  eliminados + filas con error da el total de filas del archivo, y volver a importar el mismo archivo da "Creados: 0,
  actualizados: 15, eliminados: 1, filas con error: 1".
- Las filas con problemas se saltean y se informan con su número (la fila 1 es la primera después del encabezado).
- Si el archivo no es un csv con las 11 columnas, no se importa nada.
- La baja no cambia los cuestionarios que ya tenía el candidato: no puede volver a ingresar y, si tenía uno activo o en
  proceso, lo vence la tarea programada (CU032) cuando se cumple la vigencia o el tiempo máximo.
- El servidor acepta archivos de hasta 1 MB.

---

## Casos de uso de Diseño: dónde está cada uno

Los seis CU con diagrama de secuencia. Paquete base del backend: `ar.utn.frsf.capitalhumano`.

| CU | Pantalla (ruta del frontend) | Controller | Gestor y otras clases | Endpoints |
| --- | --- | --- | --- | --- |
| 020 Gestionar preguntas | `PantallaGestionarPreguntas` (`/preguntas`) | `controlador.PreguntaController`, `controlador.CompetenciaController` | `gestor.GestorPreguntas`, `gestor.GestorCompetencias`, `dao.PreguntaDAO` | `GET /api/preguntas`, `GET /api/competencias`, `GET /api/competencias/{id}/factores` |
| 021 Dar de alta pregunta (+ CU033) | `PantallaAltaPregunta` (`/preguntas/nueva`), `PantallaAsistenteIA` (diálogo) | `controlador.PreguntaController`, `controlador.OpcionRespuestaController` | `gestor.GestorPreguntas`, `integracion.IAsistenteIA` (`AdaptadorServicioIA`, `AsistenteIASimulado`) | `POST /api/preguntas`, `POST /api/preguntas/ia`, `GET /api/opciones-respuesta` |
| 023 Dar de baja pregunta | `PantallaBajaPregunta` (diálogo sobre `/preguntas`) | `controlador.PreguntaController` | `gestor.GestorPreguntas`, `gestor.GestorAuditoria` | `DELETE /api/preguntas/{id}` |
| 025 Evaluar candidatos | `PantallaEvaluarCandidatos` (`/evaluar-candidatos`) | `controlador.EvaluacionController`, `controlador.PuestoController` | `gestor.GestorEvaluaciones`, `gestor.GestorPuestos`, `exportacion.ExportadorExcel` | `GET /api/evaluaciones/candidatos`, `POST /api/evaluaciones/verificacion-activos`, `GET /api/puestos`, `GET /api/evaluaciones/puestos/{id}/validacion`, `POST /api/evaluaciones/claves`, `POST /api/evaluaciones`, `GET /api/evaluaciones/{id}/claves` |
| 026 Completar cuestionario | `PantallaCuestionario` (`/cuestionario`) | `controlador.CuestionarioController` | `gestor.GestorCuestionario`, `dominio.Cuestionario` + `EstadoCuestionario` (State), `FabricaEstadoCuestionario` | `POST /api/cuestionarios/{id}/ingreso`, `POST /api/cuestionarios/{id}/comienzo`, `POST /api/cuestionarios/{id}/bloques/{nro}` |
| 028 Emitir orden de mérito | `PantallaOrdenMerito` (`/orden-merito`) | `controlador.ReporteController` | `gestor.GestorReportes`, `reporte.ReporteOrdenMerito` (Strategy) | `GET /api/reportes/puestos`, `GET /api/reportes/puestos/{id}/evaluaciones`, `POST /api/reportes/ORDEN_MERITO` |

### El resto de los casos de uso

| CU | Pantalla (ruta) | Controller | Gestor |
| --- | --- | --- | --- |
| 001 Autenticar usuario | `PantallaLogin` (`/login`), `PantallaPrincipal` (`/principal`) | `AutenticacionController` | `GestorAutenticacion` con `AutenticacionConsultor` (LDAP) y `AutenticacionCandidato` |
| 006 Importar candidatos | `PantallaImportarCandidatos` (`/candidatos`) | `CandidatoController` | `GestorImportacionCandidatos` |
| 008 / 009 Gestionar y dar de alta puesto | `PantallaGestionarPuestos` (`/puestos`), `PantallaAltaPuesto` (`/puestos/nuevo`) | `PuestoController` | `GestorPuestos` |
| 012 / 013 Gestionar y dar de alta competencia | `PantallaGestionarCompetencias` (`/competencias`), `PantallaAltaCompetencia` (`/competencias/nueva`) | `CompetenciaController` | `GestorCompetencias` |
| 016 / 017 Gestionar y dar de alta factor | `PantallaGestionarFactores` (`/factores`), `PantallaAltaFactor` (`/factores/nuevo`) | `CompetenciaController` | `GestorCompetencias` |
| 022 Modificar pregunta | `PantallaModificarPregunta` (`/preguntas/{id}/modificar`) | `PreguntaController` | `GestorPreguntas` |
| 024 / 029 Gestionar y dar de alta opción de respuesta | `PantallaGestionarOpcionesRespuesta` (`/opciones-respuesta`), `PantallaAltaOpcionRespuesta` (`/opciones-respuesta/nueva`) | `OpcionRespuestaController` | `GestorOpcionesRespuesta` |
| 027 Emitir reporte comparativo | `PantallaReporteComparativo` (`/reporte-comparativo`) | `ReporteController` | `GestorReportes` con `ReporteComparativo` (Strategy) |
| 032 Finalizar cuestionarios vencidos | sin pantalla (tarea programada) | – | `TareaFinalizarCuestionarios` → `GestorCuestionario.finalizarVencidos` |

Modificar y eliminar puestos, competencias, factores y opciones de respuesta (CU010, 011, 014, 015, 018, 019, 030 y
031) no están en esta versión: sus botones muestran "Funcionalidad fuera del alcance de esta versión".

---

## Endpoints

Todas las rutas salvo el login piden el encabezado `Authorization: Bearer <token>`. Las de `/api/cuestionarios/{id}`
son solo del candidato dueño de ese cuestionario; el resto, del consultor. Los errores vuelven como
`{ "mensaje": "...", "errores": [...] }` con código 400 (validación, incluidos los códigos y nombres repetidos de
puestos, competencias, factores y opciones de respuesta), 401 (sin token o vencido: "Debe iniciar sesión para
continuar"), 403 (sin permiso: otro rol o el cuestionario de otro candidato), 404 (no existe), 405 (método no
permitido en esa ruta), 409 (pregunta duplicada, M20), 422 (regla de negocio) o 503 (servicio de IA).

Las búsquedas por texto (criterio "contiene") y los controles de código o nombre repetido no distinguen mayúsculas ni
tildes: `gestion` encuentra GESTIÓN DE PROYECTOS y no se puede dar de alta LIDER DE PROYECTO si ya existe LÍDER DE PROYECTO.

| CU | Método y ruta | Entrada → salida |
| --- | --- | --- |
| 001 | `POST /api/auth/login` | `CredencialesDTO` → `SesionDTO` |
| 006 | `POST /api/candidatos/importacion[?id=]` (multipart, campo `archivo`) · `GET /api/candidatos/importacion/{id}` · `DELETE /api/candidatos/importacion/{id}` | CSV → `ResultadoImportacionDTO` · → `AvanceImportacionDTO` · → `boolean` |
| 008 | `GET /api/puestos?codigo=&nombre=&empresa=` | → `PuestoDTO[]` |
| 009 | `GET /api/empresas` · `POST /api/puestos` | → `EmpresaDTO[]` · `PuestoAltaDTO` → `boolean` |
| 012 / 013 | `GET /api/competencias[?nombre=]` · `POST /api/competencias` | → `CompetenciaDTO[]` · `CompetenciaDTO` → `boolean` |
| 016 / 017 | `GET /api/factores?competencia=&nombre=` · `GET /api/competencias/{id}/factores` · `GET /api/competencias/{id}/ordenes-disponibles` · `POST /api/factores` | → `FactorDTO[]` · → `Integer[]` · `FactorDTO` → `boolean` |
| 020 | `GET /api/preguntas?idCompetencia=&idFactor=&nombre=` · `GET /api/preguntas/{id}` | → `PreguntaResumenDTO[]` · → `PreguntaDTO` |
| 021 | `POST /api/preguntas` | `PreguntaDTO` → `boolean` |
| 022 | `PUT /api/preguntas` (el `id` va dentro del `PreguntaDTO`) | `PreguntaDTO` → `boolean` |
| 023 | `DELETE /api/preguntas/{id}` | → `boolean` |
| 033 | `POST /api/preguntas/ia` | `SolicitudIADTO` → `PreguntaDTO` |
| 024 / 029 | `GET /api/opciones-respuesta[?nombre=]` · `GET /api/opciones-respuesta/{id}` · `POST /api/opciones-respuesta` | → `OpcionRespuestaDTO[]` · → `OpcionRespuestaDTO` · `OpcionRespuestaDTO` → `boolean` |
| 025 | `GET /api/evaluaciones/candidatos?apellido=&nombre=&nroCandidato=` · `POST /api/evaluaciones/verificacion-activos` · `GET /api/evaluaciones/puestos/{id}/validacion` · `POST /api/evaluaciones/claves` · `POST /api/evaluaciones` · `GET /api/evaluaciones/{id}/claves` | → `CandidatoGestionDTO[]` · `Long[]` → `CandidatoGestionDTO[]` · → `CompetenciaRequeridaDTO[]` · `Long[]` → `CandidatoClaveDTO[]` · `NuevaEvaluacionDTO` → `EvaluacionDTO` · → `ArchivoDTO` |
| 026 | `POST /api/cuestionarios/{id}/ingreso` · `POST /api/cuestionarios/{id}/comienzo` · `POST /api/cuestionarios/{id}/bloques/{nro}` | → `CuestionarioDTO` · → `BloqueDTO` · `RespuestaDTO[]` → `CuestionarioDTO` |
| 027 / 028 | `GET /api/reportes/puestos?codigo=&nombre=&empresa=` · `GET /api/reportes/puestos/{id}/evaluaciones` · `GET /api/reportes/puestos/{id}/evaluados` · `POST /api/reportes/{tipo}` (`ORDEN_MERITO` o `COMPARATIVO`) | → `PuestoEstadisticaDTO[]` · → `EvaluacionDTO[]` · → `CandidatoEvaluadoDTO[]` · `CriterioReporteDTO` → `ReporteDTO` |
| 032 | Sin endpoint: `TareaFinalizarCuestionarios` corre sola cada 5 minutos | |

Algunos detalles:

- Las claves de ingreso que genera el CU025 tienen 8 letras y dígitos, sin O, 0, I ni 1 (se confunden al leerlas).
- `GET /api/evaluaciones/{id}/claves` devuelve el `ArchivoDTO` del diagrama: el nombre del `.xlsx` y su contenido en
  base64. La pantalla arma el archivo y el navegador pregunta dónde guardarlo.
- `POST /api/evaluaciones` vuelve a controlar que ningún candidato tenga un cuestionario activo o en proceso. Por
  pantalla eso ya se controló en el paso 6; es una validación defensiva por si se llama directo a la API o si otro
  consultor evaluó a alguno de esos candidatos mientras tanto. Si pasa, responde 422 con M27 y la pantalla muestra
  el mismo aviso que en el paso 6; si mientras tanto le sacaron preguntas al modelo del puesto, el 422 trae M28 y sale
  el aviso del 9.A.
- En el CU006 la pantalla manda un `id` propio en `POST /api/candidatos/importacion?id=...`. Mientras importa, consulta
  `GET /api/candidatos/importacion/{id}` (filas procesadas y total) para la barra de avance. Cancelar hace
  `DELETE /api/candidatos/importacion/{id}`: el backend corta en la fila siguiente y deshace todo (no queda ningún
  candidato importado); devuelve `false` si no hay ninguna importación en curso con ese id. Si se cancela mientras el
  archivo todavía se sube y se sale de la pantalla, la pantalla corta la subida y el backend responde 400 ("El archivo
  no llegó completo."), sin importar nada. Sin `id` la importación funciona igual, pero no se puede seguir ni cancelar. Estos dos endpoints (y el `AvanceImportacionDTO`) son un
  agregado al diseño entregado, para la barra de avance y el cancelar que pide el enunciado; `importar(archivo)` sigue
  igual que en el diagrama de clases.
- Dos métodos privados tienen una firma distinta a la del diagrama de clases: `GestorEvaluaciones.copiarModelo(p, ev)`
  recibe también la evaluación y le agrega cada competencia copiada en la misma vuelta, como en la secuencia del CU025,
  y `GestorPuestos.validar(datos, empresa)` recibe la empresa ya buscada para no consultarla dos veces.
- En el CU028, `ReporteOrdenMerito` tiene el `ordenar(filas)` del diagrama (mayor puntaje, menor tiempo, menos
  accesos, apellido y nombre) y una sobrecarga privada `ordenar(filas, criterio)` para la lista de los que no alcanzaron
  el mínimo, que la secuencia ordena solo por puntaje.

### Probar desde Swagger

`http://localhost:8080/swagger-ui.html` tiene un grupo por CU o por CU relacionados (por ejemplo *CU008 y CU009
Puestos*), en orden, y dentro de cada grupo los endpoints numerados en el orden en que aparecen (Swagger muestra
juntas las operaciones de una misma ruta). Cada uno dice qué paso del CU resuelve y trae ejemplos listos para ejecutar
con la base recién cargada.

1. En **CU001** → `POST /api/auth/login`, elegir el ejemplo *Consultor JPEREZ* y **Execute**. Copiar el `token` de la respuesta.
2. Botón **Authorize** (arriba a la derecha): pegar el token (sin la palabra Bearer) y **Authorize**. Queda guardado
   aunque se recargue la página.
3. Recorrer los grupos: elegir el ejemplo (si hay más de uno) y **Execute**. Los que tienen errores de propósito
   (por ejemplo *Código existente (2.B)*) muestran la respuesta de error con su mensaje.
4. **CU026** es del candidato: autenticarse con el ejemplo *Candidato LÓPEZ*, **Authorize** con ese token (Logout y
   pegar el nuevo) y seguir ingreso → comienzo → bloques. Los ids de las preguntas del bloque salen de la respuesta de
   comienzo.

### Ejemplos con curl

Con la base recién cargada. Están escritos para bash: en Windows se pueden pegar en **Git Bash** (viene con Git). En
PowerShell `curl` es otro comando y las comillas cambian, así que ahí conviene usar Swagger, que tiene los mismos ejemplos.
Las tildes y la ¿ de los cuerpos JSON están escritas como `\u00d3` (Ó), `\u00cd` (Í) y `\u00bf` (¿): en Git Bash el
curl de Windows manda las tildes en otra codificación y el backend responde 400 (*Los datos enviados no tienen el
formato esperado*). El backend las guarda con su tilde.

```bash
# CU001: login del consultor (guardar el token)
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"tipoAcceso":"CONSULTOR","usuario":"JPEREZ","contrasenia":"jperez2026"}'
TOKEN=<token devuelto>

# CU001: login del candidato (devuelve el token y el idCuestionario)
curl -s -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"tipoAcceso":"CANDIDATO","tipoDocumento":"DNI","nroDocumento":"40111222","clave":"T6Q9D2LM"}'
TOKEN_CANDIDATO=<token devuelto>

# CU006: importar el csv de ejemplo (desde la raiz del repo)
curl -s -X POST http://localhost:8080/api/candidatos/importacion -H "Authorization: Bearer $TOKEN" \
  -F "archivo=@db/candidatos.csv"
# con un id se puede consultar el avance o cancelar desde otra terminal mientras importa; el csv de ejemplo termina
# enseguida, asi que despues el GET da 404 ("No hay una importacion en curso con ese id") y el DELETE devuelve false.
# Importarlo por segunda vez da creados 0, actualizados 15, eliminados 1.
curl -s -X POST "http://localhost:8080/api/candidatos/importacion?id=prueba1" -H "Authorization: Bearer $TOKEN" \
  -F "archivo=@db/candidatos.csv"
curl -s http://localhost:8080/api/candidatos/importacion/prueba1 -H "Authorization: Bearer $TOKEN"
curl -s -X DELETE http://localhost:8080/api/candidatos/importacion/prueba1 -H "Authorization: Bearer $TOKEN"

# CU008: buscar puestos de una empresa que contenga "litoral"
curl -s "http://localhost:8080/api/puestos?empresa=litoral" -H "Authorization: Bearer $TOKEN"

# CU009: empresas para el combo y alta de un puesto con sus competencias (ponderacion de 0 a 10)
curl -s http://localhost:8080/api/empresas -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/puestos -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"codigo":"DEV-SS-05","nombre":"DESARROLLADOR JAVA SEMI SENIOR","descripcion":"DESARROLLO DE APLICACIONES JAVA.","idEmpresa":1,"competencias":[{"idCompetencia":3,"ponderacion":6},{"idCompetencia":2,"ponderacion":7.5}]}'

# CU012 / CU013: buscar competencias (sin nombre lista todas) y dar de alta una
curl -s "http://localhost:8080/api/competencias?nombre=gestion" -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/competencias -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"codigo":"COMP-NEG","nombre":"NEGOCIACI\u00d3N","descripcion":"CAPACIDAD PARA LLEGAR A ACUERDOS."}'

# CU016 / CU017: buscar factores, numeros de orden libres de GESTION DE PROYECTOS y alta de un factor
curl -s "http://localhost:8080/api/factores?competencia=proyectos" -H "Authorization: Bearer $TOKEN"
curl -s http://localhost:8080/api/competencias/1/ordenes-disponibles -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/factores -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"codigo":"FAC-GP-RIE","nombre":"GESTI\u00d3N DE RIESGOS","descripcion":"IDENTIFICACI\u00d3N Y TRATAMIENTO DE RIESGOS.","nroOrden":4,"idCompetencia":1}'

# CU020: buscar preguntas de un factor que contengan "WBS"
curl -s "http://localhost:8080/api/preguntas?idFactor=1&nombre=wbs" -H "Authorization: Bearer $TOKEN"

# CU021: alta de pregunta (las ponderaciones suman 10)
curl -s -X POST http://localhost:8080/api/preguntas -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"idCompetencia":1,"idFactor":1,"nombre":"ALCANCE Y CAMBIOS","enunciado":"\u00bfTODO CAMBIO DE ALCANCE DEBE PASAR POR CONTROL DE CAMBIOS?","descripcion":null,"idOpcionRespuesta":1,"ponderaciones":[{"idItem":1,"ponderacion":10},{"idItem":2,"ponderacion":0}]}'

# CU033: generar una pregunta con IA para GESTION DEL TIEMPO (con IA_PROVEEDOR=simulado no llama a Gemini)
curl -s -X POST http://localhost:8080/api/preguntas/ia -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"idCompetencia":1,"idFactor":2}'

# CU022: ver y modificar la pregunta 2 (competencia y factor no cambian)
curl -s http://localhost:8080/api/preguntas/2 -H "Authorization: Bearer $TOKEN"
curl -s -X PUT http://localhost:8080/api/preguntas -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"id":2,"nombre":"L\u00cdNEA BASE DE REQUERIMIENTOS","enunciado":"\u00bfLA L\u00cdNEA BASE DE REQUERIMIENTOS SE APRUEBA ANTES DE PLANIFICAR?","descripcion":null,"idOpcionRespuesta":1,"ponderaciones":[{"idItem":1,"ponderacion":7.5},{"idItem":2,"ponderacion":2.5}]}'

# CU023: baja de pregunta (queda registrada en la auditoria)
curl -s -X DELETE http://localhost:8080/api/preguntas/3 -H "Authorization: Bearer $TOKEN"

# CU024 / CU029: buscar opciones de respuesta y dar de alta un conjunto (orden consecutivo desde 1)
curl -s "http://localhost:8080/api/opciones-respuesta?nombre=escala" -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/opciones-respuesta -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"nombre":"FRECUENCIA","descripcion":"FRECUENCIA CON LA QUE OCURRE UNA CONDUCTA","items":[{"orden":1,"descripcion":"NUNCA"},{"orden":2,"descripcion":"A VECES"},{"orden":3,"descripcion":"SIEMPRE"}]}'

# CU025: buscar a ACOSTA (id 18), controlar activos, validar el puesto 1, generar claves y registrar la evaluacion
curl -s "http://localhost:8080/api/evaluaciones/candidatos?apellido=acosta" -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/evaluaciones/verificacion-activos -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '[18]'
curl -s http://localhost:8080/api/evaluaciones/puestos/1/validacion -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/evaluaciones/claves -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '[18]'
curl -s -X POST http://localhost:8080/api/evaluaciones -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"idPuesto":1,"candidatos":[{"idCandidato":18,"apellido":"ACOSTA","nombre":"MART\u00cdN","tipoDocumento":"DNI","nroDocumento":"33444555","clave":"<clave generada>"}]}'
# el Excel viene como ArchivoDTO (contenido en base64): asi se guarda con su nombre
curl -s http://localhost:8080/api/evaluaciones/<id devuelto>/claves -H "Authorization: Bearer $TOKEN" \
  | python3 -c 'import sys,json,base64; a=json.load(sys.stdin); open(a["nombre"],"wb").write(base64.b64decode(a["contenido"]))'
# (en Windows "python3" suele abrir la Microsoft Store: usar PowerShell, guardando antes el token con $TOKEN = "<token devuelto>")
#   $a = Invoke-RestMethod http://localhost:8080/api/evaluaciones/<id>/claves -Headers @{Authorization = "Bearer $TOKEN"}
#   [IO.File]::WriteAllBytes("$PWD\$($a.nombre)", [Convert]::FromBase64String($a.contenido))

# CU026: LOPEZ (cuestionario 5) ingresa, acepta las instrucciones y responde el bloque 1
curl -s -X POST http://localhost:8080/api/cuestionarios/5/ingreso -H "Authorization: Bearer $TOKEN_CANDIDATO"
curl -s -X POST http://localhost:8080/api/cuestionarios/5/comienzo -H "Authorization: Bearer $TOKEN_CANDIDATO"
curl -s -X POST http://localhost:8080/api/cuestionarios/5/bloques/1 -H "Authorization: Bearer $TOKEN_CANDIDATO" -H "Content-Type: application/json" \
  -d '[{"idPregunta":<id>,"idOpcion":<id>}, ...]'   # una respuesta por cada pregunta del bloque que devolvio /comienzo

# CU027: candidatos que completaron el puesto 1 y comparativo de GOMEZ (cuestionario 1)
curl -s http://localhost:8080/api/reportes/puestos/1/evaluados -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/reportes/COMPARATIVO -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"idPuesto":1,"idsEvaluaciones":[],"idCuestionario":1}'

# CU028: puestos con estadisticas, sus evaluaciones y el orden de merito de las dos evaluaciones del puesto 1
curl -s "http://localhost:8080/api/reportes/puestos?codigo=dev" -H "Authorization: Bearer $TOKEN"
curl -s http://localhost:8080/api/reportes/puestos/1/evaluaciones -H "Authorization: Bearer $TOKEN"
curl -s -X POST http://localhost:8080/api/reportes/ORDEN_MERITO -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"idPuesto":1,"idsEvaluaciones":[1,2],"idCuestionario":null}'
```

En Swagger (`/swagger-ui.html`) están los mismos ejemplos, con los DTO de entrada y salida de cada endpoint.

---

## Patrones de diseño

| Patrón | Dónde |
| --- | --- |
| DAO | `dao.DAO<T, ID>`, una interfaz por entidad y su implementación en `dao.jpa` (con `EntityManager`) |
| Adapter | `autenticacion.AdaptadorLDAP` (adapta `LdapTemplate` a `IServicioDirectorio`); `integracion.AdaptadorServicioIA` (adapta la API de Gemini a `IAsistenteIA`) |
| Strategy | `GestorAutenticacion` elige `AutenticacionConsultor` o `AutenticacionCandidato`; `GestorReportes` elige `ReporteOrdenMerito` o `ReporteComparativo` |
| State | `dominio.Cuestionario` delega en `EstadoCuestionario` (`EstadoActivo`, `EstadoEnProceso`, `EstadoCompleto`, `EstadoIncompleto`, `EstadoSinContestar`) |
| Factory Method | `dominio.FabricaEstadoCuestionario.crearEstado(nombre)`, usada por `ConversorEstadoCuestionario` al leer de la base y en cada cambio de estado |

---

## Diagramas

En `docs/diagramas/`: clases, secuencia de CU020, CU021, CU023, CU025, CU026 y CU028, entidad-relación y despliegue,
cada uno en SVG y con su código fuente.

---

## Forma de trabajo

- Ramas: `main` (entregas), `develop` (integración) y `feature/<tema>`. Todo entra por pull request con una aprobación.
- Commits con Conventional Commits en español (`feat(cu020): ...`, `fix: ...`, `test: ...`, `docs: ...`).
- Etiquetas: `v1.0-disenio` (entrega de Diseño de Sistemas) y `v2.0` (entrega de Desarrollo de Software).
