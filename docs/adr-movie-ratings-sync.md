# ADR: sincronización de las vistas de calificaciones

- **Estado:** propuesta de producción basada en `master` y `feature/movie-ratings-synchronization`.
- **Contexto:** las calificaciones van de 1 a 5 estrellas y solo se aceptan para una función ya iniciada si el cliente tiene una compra confirmada. La escritura PostgreSQL debe ser rápida; cartelera, promedio, lista y ranking se consultan desde Redis. Una vista inmediata reduce el desfase, pero acopla la respuesta del comando a Redis; Kafka eventual desacopla la escritura y permite tolerar latencia, a cambio de datos temporalmente obsoletos.

## Decisiones

| Vista Redis | Sincronización de producción | Clave | Motivo y consistencia |
|---|---|---|---|
| Resumen por película (promedio y cantidad) | **EVENTUAL**, por evento `MovieRated` consumido desde Kafka | `cinema:movie-rating-summary:{movieId}` | Es la vista principal de lectura. El comando no espera al proyector; promedio y cantidad pueden quedar atrasados hasta que el consumidor procese el evento. |
| Lista de calificaciones por película | **EVENTUAL**, por el mismo evento | `cinema:movie-ratings:{movieId}` (hash, campo `customerId`) | La escritura en el hash reemplaza la puntuación del cliente y permite reproyectar el mismo evento sin duplicar la calificación. La lista comparte la ventana de desfase del consumidor. |
| Ranking de películas mejor calificadas | **EVENTUAL** por evento y reconciliación programada | `cinema:top-rated-movies` (sorted set, miembro `movieId`, score promedio) | El proyector actualiza el promedio al consumir; un job recalcula el ranking cada 30 segundos y el rebuild lo vuelve a generar. La corrección programada limita errores de vista, pero no recupera por sí sola un evento perdido antes de Kafka. |

`IMMEDIATE` continúa disponible para desarrollo o una operación que priorice frescura sobre latencia: ejecuta los proyectores síncronos y puede propagar su coste al comando. En producción se elige `EVENTUAL` para las tres vistas; el horizonte normal de obsolescencia es el tiempo de publicación, espera artificial configurada y consumo Kafka. La espera de demostración se configura con `cinema.synchronization.eventual.artificial-delay` (por defecto `0ms`). Para el ranking, el ciclo de `cinema.synchronization.top-rated-movies.cron` (por defecto `*/30 * * * * *`) agrega una reconciliación periódica.

## Clave y recuperación

`MovieRated.aggregateId()` es el `movieId`, y `DomainEventEnvelope.partitionKey()` lo usa como clave Kafka (texto decimal). Así, los eventos de una película quedan ordenados en una partición, lo que evita aplicar un reemplazo antes que la calificación que lo precede; el coste es concentrar películas populares en una sola partición y limitar su paralelismo. Los proyectores son idempotentes frente a la repetición del mismo evento: la lista usa `customerId` como campo, el resumen se vuelve a calcular desde esa lista y el ranking asigna el score por `movieId`.

La aplicación no tiene Outbox. Si PostgreSQL confirma la calificación y Kafka no acepta el evento, puede perderse la actualización eventual y la obsolescencia deja de tener un límite garantizado; reiniciar Kafka no reproduce un evento que nunca quedó en el broker. La recuperación operativa es ejecutar `POST /api/administration/read-models/rebuild`, que reconstruye las vistas desde PostgreSQL. `cinema.synchronization.rebuild-on-startup=true` también las reconstruye al iniciar el servicio. Para producción con garantía de entrega, la siguiente evolución recomendada es un Outbox transaccional y reintentos observables.
