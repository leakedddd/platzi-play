# Arquitectura del proyecto y patron Data Mapper

## La arquitectura en capas del proyecto

Este proyecto implementa una **arquitectura en capas** combinada con el **patron Data Mapper** y el principio de **Inversion de Dependencias**. El objetivo principal es que cada capa solo conozca lo que necesita y nada mas.

```
HTTP Request
     ↓
[ web ]         MovieController        → recibe/devuelve MovieDto
     ↓
[ domain ]      MovieService           → logica de negocio, usa MovieDto
[ domain ]      MovieRepository        → contrato (interfaz)
     ↓
[ persistence ] MovieEntityRepository  → implementacion del contrato
[ persistence ] MovieMapper            → convierte Entity ↔ Dto
[ persistence ] CrudMovieEntity        → habla con la BD, usa MovieEntity
[ persistence ] MovieEntity            → representa la tabla en BD
     ↓
[ Base de datos ] PostgreSQL
```

---

## Recorrido completo con tu codigo

### 1. MovieEntity — representa la tabla en BD

```java
@Entity
@Table(name = "platzi_play_peliculas")
public class MovieEntity {
    private Long id;
    private String title;
    private Integer length;      // nombre de columna en BD
    private String gender;       // nombre de columna en BD
    private LocalDate releaseDate;
    private BigDecimal clasification; // nombre de columna en BD
    private String state;
}
```

Esta clase es el espejo exacto de la tabla en PostgreSQL. Tiene los nombres
y tipos que la BD maneja. Nunca deberia salir de la capa de persistencia.

---

### 2. CrudMovieEntity — acceso directo a la BD

```java
public interface CrudMovieEntity extends CrudRepository<MovieEntity, Long> {
    // Hereda: findAll(), findById(), save(), delete(), count()...
}
```

Spring Data JPA genera la implementacion automaticamente. Solo habla en terminos
de `MovieEntity` — no sabe nada de DTOs ni del mundo exterior.

---

### 3. MovieDto — el objeto que viaja hacia afuera

```java
public record MovieDto(
    String title,
    Integer duration,   // nombre amigable para la API
    String genre,       // nombre amigable para la API
    LocalDate releaseDate,
    Double rating       // nombre amigable para la API
) {}
```

Es la "vista publica" de una pelicula. Tiene nombres pensados para el cliente
de la API, no para la BD. Tampoco expone campos internos como `state` o `id`.

---

### 4. MovieMapper — el patron Data Mapper

```java
@Mapper(componentModel = "spring")
public interface MovieMapper {
    @Mapping(source = "length",       target = "duration")
    @Mapping(source = "gender",       target = "genre")
    @Mapping(source = "clasification", target = "rating")
    MovieDto toDto(MovieEntity entity);
    List<MovieDto> toDto(Iterable<MovieEntity> entities);
}
```

Aqui vive el **patron Data Mapper**. Su unica responsabilidad es traducir entre
`MovieEntity` y `MovieDto`. MapStruct genera la implementacion en tiempo de
compilacion leyendo los tipos del parametro y del retorno — el nombre del metodo
no importa, lo que importa es `MovieEntity → MovieDto`.

Campos con mismo nombre se mapean solos. Solo necesitas `@Mapping` cuando
los nombres difieren:

| MovieEntity    | MovieDto   |
|----------------|------------|
| `length`       | `duration` |
| `gender`       | `genre`    |
| `clasification`| `rating`   |
| `title`        | `title`    ← se mapea solo |
| `releaseDate`  | `releaseDate` ← se mapea solo |

---

### 5. MovieRepository — el contrato (interfaz)

```java
public interface MovieRepository {
    List<MovieDto> getAll();
}
```

Esta interfaz es el **contrato** que el dominio le exige a la persistencia.
Define QUE se puede hacer, pero no COMO. Vive en la capa `domain`, lo que
significa que el dominio no depende de la persistencia — es al reves.

---

### 6. MovieEntityRepository — la implementacion del contrato

```java
@Repository
public class MovieEntityRepository implements MovieRepository {
    private final CrudMovieEntity crudMovieEntity;
    private final MovieMapper movieMapper;

    public MovieEntityRepository(CrudMovieEntity crudMovieEntity, MovieMapper movieMapper) {
        this.crudMovieEntity = crudMovieEntity;
        this.movieMapper = movieMapper;
    }

    @Override
    public List<MovieDto> getAll() {
        return this.movieMapper.toDto(this.crudMovieEntity.findAll());
    }
}
```

Aqui esta la logica real. Usa `CrudMovieEntity` para ir a BD, obtiene
`MovieEntity`, y usa `MovieMapper` para convertirlos a `MovieDto`. Es la
unica clase que conoce tanto el mundo de la BD como el del dominio.

---

### 7. MovieService — logica de negocio

```java
@Service
public class MovieService {
    private final MovieRepository movieRepository;

    public MovieService(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }

    public List<MovieDto> getAll() {
        return this.movieRepository.getAll();
    }
}
```

El servicio recibe `MovieRepository` (la interfaz). Spring detecta que
`MovieEntityRepository` la implementa e inyecta esa instancia automaticamente.
El servicio **nunca sabe** que existe `MovieEntityRepository` — solo conoce
el contrato.

---

### 8. MovieController — punto de entrada HTTP

```java
@RestController
public class MovieController {
    private final MovieService movieService;

    public MovieController(MovieService movieService) {
        this.movieService = movieService;
    }

    @GetMapping("/movies")
    public List<MovieDto> getAll() {
        return this.movieService.getAll();
    }
}
```

Solo recibe la peticion HTTP y delega al servicio. Devuelve `MovieDto`
directamente — Spring lo serializa a JSON automaticamente.

---

## El patron Data Mapper explicado a fondo

El patron **Data Mapper** separa el objeto de dominio (lo que usa tu logica
de negocio) del objeto de persistencia (lo que representa la BD).

```
Sin Data Mapper:
    BD → MovieEntity → Controller (la entidad llega hasta el cliente)
    Problemas: expones columnas internas, cambios en BD rompen la API

Con Data Mapper:
    BD → MovieEntity → [MovieMapper] → MovieDto → Controller
    La entidad nunca sale de la capa de persistencia
```

### Por que es importante separar Entity de DTO

Imagina que manana agregas una columna `password` a la tabla. Sin Data Mapper
ese campo llegaria automaticamente al JSON de la API. Con Data Mapper,
`MovieDto` no tiene ese campo y nunca se expone.

```java
// MovieEntity tiene todo lo de la BD (incluyendo campos sensibles o internos)
private String state;        // estado interno, el cliente no necesita esto
private BigDecimal clasification; // nombre feo de BD

// MovieDto solo tiene lo que el cliente necesita ver
Integer duration;  // nombre limpio
String genre;      // nombre limpio
// state no existe aqui — nunca se expone
```

---

## Todos los beneficios de esta arquitectura

### 1. Puedes cambiar la BD sin tocar el dominio

Si manana migras de PostgreSQL a MongoDB, solo reescribes `MovieEntityRepository`
con la logica de Mongo. `MovieService`, `MovieController` y `MovieDto` no
cambian ni una linea.

```
Hoy:    MovieEntityRepository → PostgreSQL (JPA)
Manana: MovieMongoRepository  → MongoDB
        ↑ solo cambias esto, el resto igual
```

### 2. Puedes cambiar la API sin tocar la BD

Si el cliente pide renombrar `duration` a `lengthInMinutes` en el JSON,
solo cambias `MovieDto`. La tabla en BD no se toca, la entidad no se toca.

### 3. No expones datos internos ni sensibles

`MovieEntity` tiene `state` (estado interno de la pelicula en el sistema).
`MovieDto` no lo tiene. El cliente de la API jamas ve ese campo porque
el mapper simplemente no lo incluye.

### 4. Tests unitarios simples y rapidos

Como `MovieService` depende de la interfaz `MovieRepository` y no de la
implementacion concreta, puedes testearlo sin BD:

```java
// Test de MovieService sin levantar Spring ni BD
MovieRepository mockRepo = mock(MovieRepository.class);
when(mockRepo.getAll()).thenReturn(List.of(new MovieDto("Shrek", 90, ...)));

MovieService service = new MovieService(mockRepo);
List<MovieDto> result = service.getAll();

// Rapido, sin BD, sin Spring context
```

### 5. Cada clase tiene una sola responsabilidad

| Clase                  | Unica responsabilidad                        |
|------------------------|----------------------------------------------|
| `MovieEntity`          | Representar la tabla en BD                   |
| `CrudMovieEntity`      | Operaciones CRUD contra BD                   |
| `MovieMapper`          | Traducir Entity ↔ Dto                        |
| `MovieRepository`      | Definir el contrato del repositorio          |
| `MovieEntityRepository`| Implementar el contrato usando JPA           |
| `MovieService`         | Logica de negocio                            |
| `MovieController`      | Recibir HTTP y delegar al servicio           |
| `MovieDto`             | Representar los datos publicos de una pelicula|

### 6. El dominio no depende de la infraestructura

La capa `domain` (donde viven `MovieService`, `MovieRepository`, `MovieDto`)
no importa ninguna clase de `persistence`. Es al reves: `persistence` depende
de `domain`. Esto es la **Inversion de Dependencias**.

```
domain/
  MovieRepository  (interfaz — define el contrato)
  MovieService     (usa el contrato)
  MovieDto

persistence/
  MovieEntityRepository  (implementa el contrato de domain)
  MovieMapper
  MovieEntity
  CrudMovieEntity
```

Si eliminaras la carpeta `persistence` entera, el codigo de `domain` seguiria
compilando perfectamente. El dominio no sabe que existe JPA ni PostgreSQL.

### 7. Facil de escalar con nuevos metodos

Agregar `getById(Long id)` es mecanico y ordenado:

```java
// 1. Agregas el metodo al contrato
interface MovieRepository {
    List<MovieDto> getAll();
    Optional<MovieDto> getById(Long id); // nuevo
}

// 2. Implementas en MovieEntityRepository
public Optional<MovieDto> getById(Long id) {
    return crudMovieEntity.findById(id)
        .map(movieMapper::toDto);
}

// 3. Usas en MovieService
public Optional<MovieDto> getById(Long id) {
    return movieRepository.getById(id);
}

// 4. Expones en MovieController
@GetMapping("/movies/{id}")
public Optional<MovieDto> getById(@PathVariable Long id) {
    return movieService.getById(id);
}
```

Cada capa solo agrega lo que le corresponde. Nada mas.
