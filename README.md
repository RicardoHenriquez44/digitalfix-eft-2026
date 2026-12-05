# DigitalFix — frontend React

Aplicación React + TypeScript + Vite para operar DigitalFix desde un navegador. El frontend se ejecuta localmente y consume las APIs autenticadas del BFF; no se conecta directamente a los puertos de cada microservicio.

## Requisitos

- Node.js LTS y npm.
- Backend DigitalFix iniciado con Docker Compose.
- Aplicación SPA de Microsoft Entra ID configurada con la URI de redirección `http://localhost:5173`.
- Scope delegado de la API que incluya `access_as_user`, concedido a la aplicación SPA.

## Configuración local

1. Copia `.env.example` como `.env`; ya contiene los identificadores públicos de las aplicaciones Microsoft Entra ID entregadas para DigitalFix.
2. No agregues secretos de cliente: una aplicación SPA no puede mantenerlos confidenciales. Registra `http://localhost:5173` como URI de redirección de la SPA y permite ese origen en CORS del backend.
3. Conserva `VITE_API_URL=http://localhost:8080` para usar el BFF publicado por Docker Compose.

Para producción, configura la URI de redirección de la SPA y `CORS_ALLOWED_ORIGIN` con `https://digitalfix.world`, y publica el frontend con esos mismos valores. Define también `VITE_API_URL` con la URL pública del BFF; no uses las URL locales de desarrollo en producción.

## Inicio

Primero inicia las dos bases de datos locales. Desde `digitalfix-backend-main`, crea su `.env` con contraseñas nuevas para `DB_PASSWORD` y `RABBITMQ_PASSWORD`:

```powershell
Copy-Item .env.example .env
notepad .env
docker compose -f compose.database.local.yaml up -d
docker compose -f compose.database.local.yaml ps
```

Después inicia el clúster RabbitMQ. Desde `digitalfix-backend-main\digitalfix-rabbitmq-cluster`, crea el `.env` del clúster con los mismos valores de `RABBITMQ_PASSWORD` y un `RABBITMQ_ERLANG_COOKIE` aleatorio:

```powershell
Copy-Item .env.example .env
notepad .env
docker compose up -d
docker compose ps
```

Cuando ambas bases indiquen `healthy` y RabbitMQ esté en ejecución, vuelve a `digitalfix-backend-main`:

```powershell
docker compose -f compose.integrado.local.yaml up --build -d
docker compose -f compose.integrado.local.yaml ps
```

Las bases guardan sus datos en volúmenes de Docker. Para pararlas conserva los datos y usa `docker compose -f compose.database.local.yaml down`; no agregues `-v` salvo que quieras borrarlos.

En otra terminal, desde la carpeta del frontend:

```powershell
npm ci
npm run dev
```

Abre `http://localhost:5173` e inicia sesión con la cuenta autorizada en Microsoft Entra ID. Mantén el frontend en ese origen para que coincidan la URI de redirección y el origen CORS del BFF. Para detener la interfaz, usa `Ctrl+C`; para detener los microservicios, ejecuta `docker compose -f compose.integrado.local.yaml down` desde la carpeta del backend.

## Funcionalidades conectadas

- Órdenes: consulta, creación y actualización de estado.
- Catálogo: consulta, creación y edición de servicios y repuestos.
- Panel y reportes: KPIs de 24 horas, 7 días o 30 días; descarga CSV.
- Auditoría: eventos procesados desde RabbitMQ, persistidos en PostgreSQL y consultados mediante el BFF.
- Administración RabbitMQ: API local en `http://localhost:8085/api/rabbit` para crear y eliminar colas, exchanges y bindings de prueba. Solo permite recursos con el prefijo `digitalfix.test.`; las eliminaciones son permanentes. El puerto está publicado solo en loopback y esta API no se expone a Internet.

La API responde a través de `http://localhost:8080`. Las pantallas muestran errores de autenticación, configuración o conectividad cuando una solicitud falla.
El consumidor de auditoría usa `AUDIT_DB_URL`, `AUDIT_DB_USER` y `AUDIT_DB_PASSWORD`. En `.env` para Docker, el host PostgreSQL debe ser `host.docker.internal` (no `localhost`); si definiste antes `AUDIT_DB_URL` en PowerShell, actualízalo también en esa terminal, porque prevalece sobre `.env`. Para ejecutar el servicio Java directamente en Windows, usa `localhost`. Mantén las contraseñas solo en `.env`, que está ignorado por Git. Al detener la solución integrada, ejecuta `docker compose -f compose.integrado.local.yaml down`; el clúster RabbitMQ se detiene desde su propia carpeta con `docker compose down`.

La API de administración RabbitMQ acepta `DELETE /api/rabbit/bindings` con un cuerpo JSON `{"queue":"digitalfix.test.queue","exchange":"digitalfix.test.exchange","routingKey":"order.created"}` para eliminar un binding de prueba.

## Actividad Kafka: pipeline bancario

El ejercicio está implementado como un microservicio de laboratorio separado, para mantener los eventos existentes de DigitalFix en RabbitMQ. No requiere iniciar el resto de los servicios ni configurar Azure o PostgreSQL.

Desde `digitalfix-backend-main`, inicia Kafka, Kafka UI y el pipeline:

```powershell
docker compose -f compose.kafka.local.yaml up --build -d
```

El pipeline escucha en `SERVER_PORT` (8083 por defecto). Docker Compose usa los nombres internos de los brokers; al ejecutar la aplicación Java directamente en Windows, configura `KAFKA_BOOTSTRAP_SERVERS=localhost:9092`.

Envía transacciones a `http://localhost:8083/api/banco/transaccion`:

```powershell
Invoke-RestMethod -Method Post -Uri http://localhost:8083/api/banco/transaccion -ContentType 'application/json' -Body '{"usuario":"juan","monto":500,"origen":"app"}'
Invoke-RestMethod -Method Post -Uri http://localhost:8083/api/banco/transaccion -ContentType 'application/json' -Body '{"usuario":"juan","monto":15000,"origen":"cajero"}'
Invoke-RestMethod -Method Post -Uri http://localhost:8083/api/banco/transaccion -ContentType 'application/json' -Body '{"usuario":"juan","monto":5,"origen":"app"}'
```

La primera transacción se procesa sin alerta, la segunda produce una alerta `SOSPECHOSA` y la tercera se filtra. El campo `moneda` es opcional (por defecto `USD`); se pueden probar `CLP`, `EUR` y `GBP` con tasas simuladas. El filtro ignora montos originales menores a 10; la alerta se activa si el monto convertido supera USD 10.000 y los totales por usuario se acumulan en USD.

En Kafka UI (`http://localhost:8087`) revisa los topics `banco-transacciones`, `banco-alertas` y `banco-totales-usuario`. Detén el laboratorio con `docker compose -f compose.kafka.local.yaml down`. La API no tiene autenticación y solo se publica en loopback: es exclusivamente para desarrollo local, no para datos bancarios reales.

El microservicio también expone administración Kafka local en `http://localhost:8083/api/kafka`:

- `GET /topics`: lista topics, particiones, réplicas y configuraciones.
- `POST /topics`: crea un topic con `name`, `partitions`, `replicationFactor` y `configs` opcional.
- `PUT /topics/{name}/configs`: actualiza configuraciones enviando un objeto JSON clave-valor.
- `DELETE /topics/{name}/configs/{key}`: restablece una configuración del topic.
- `DELETE /topics/{name}`: elimina un topic.
- `GET /consumer-groups`: inspecciona los grupos y su estado.

El Compose levanta un ensemble de tres nodos ZooKeeper y tres brokers Kafka. Los clientes locales pueden conectarse a ZooKeeper por `localhost:2181`, `localhost:2182` y `localhost:2183`. La inicialización asigna 3 particiones y factor de réplica 3 a los topics. `banco-transacciones` retiene 7 días, `banco-alertas` 30 días y `banco-totales-usuario` usa compactación por clave; `sensor-topic` permite demostrar límites por tiempo y tamaño. Kafka Streams procesa con `exactly_once_v2` para confirmar conjuntamente offsets y resultados, evitando duplicar salidas por reintentos internos. Los datos de ZooKeeper se conservan en volúmenes con nombre al detener Compose.
