# Inyeccion de Dependencias en Spring

## @Autowired en campo (field injection)

```java
@Service
public class MovieService {

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private MovieMapper movieMapper;
}
```

**Problemas:**
- El campo es `private` pero Spring lo inyecta igual usando **reflection** — rompe el encapsulamiento
- No puedes hacer la clase `final`
- Para testear necesitas Spring o reflection, no puedes simplemente hacer `new MovieService(mockRepo, mockMapper)`
- La dependencia queda **oculta** — no es obvio al construir el objeto que necesita esas dependencias

---

## Inyeccion por constructor (recomendada)

```java
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieMapper movieMapper;

    public MovieService(MovieRepository movieRepository, MovieMapper movieMapper) {
        this.movieRepository = movieRepository;
        this.movieMapper = movieMapper;
    }
}
```

**Ventajas:**
- Los campos pueden ser `final` → inmutables, mas seguro
- Las dependencias son **explicitas** — el constructor deja claro que necesita el objeto para funcionar
- Facil de testear: `new MovieService(mockRepo, mockMapper)` sin Spring
- Si falta una dependencia, el error ocurre al **arrancar** la app, no en runtime

---

## El truco con Lombok

Como el constructor puede ser verboso, en proyectos reales se usa `@RequiredArgsConstructor` de Lombok:

```java
@Service
@RequiredArgsConstructor  // genera el constructor automaticamente
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieMapper movieMapper;
    // Lombok genera el constructor con ambas dependencias
}
```

---

## Por que Spring permite omitir @Autowired en el constructor

Si la clase tiene **un solo constructor**, Spring lo detecta automaticamente y lo usa para inyectar:

```java
@Service
public class MovieService {

    private final MovieRepository movieRepository;

    // Spring detecta este constructor solo, no necesita @Autowired
    public MovieService(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
    }
}
```

---

## Que es Reflection

Es una caracteristica de Java que permite **inspeccionar y modificar cualquier cosa en tiempo de ejecucion**, ignorando los modificadores de acceso (`private`, `final`, etc.).

```java
// Spring hace algo asi internamente con @Autowired en campo:
Field field = MovieService.class.getDeclaredField("movieRepository");
field.setAccessible(true); // fuerza acceso aunque sea private
field.set(movieServiceInstance, elRepositorio); // lo inyecta igual
```

Spring literalmente **fuerza la escritura** del campo aunque sea `private`. Funciona, pero es una trampa — estas confiando en un mecanismo que viola las reglas del lenguaje.

---

## Encapsulamiento

Es el principio de que un objeto **controla su propio estado**. `private` existe para que nadie de afuera pueda tocar directamente los campos de tu clase.

```java
// Con @Autowired Spring hace esto:
// "este campo es private? no me importa, lo escribo igual"
@Autowired
private MovieRepository movieRepository; // Spring lo viola con reflection
```

Con constructor en cambio, tu clase decide explicitamente que acepta desde afuera:

```java
// Tu defines exactamente que entra y cuando
public MovieService(MovieRepository movieRepository) {
    this.movieRepository = movieRepository;
}
```

---

## Por que no puedes usar `final` con @Autowired en campo

`final` significa que el campo **debe asignarse en el constructor y nunca mas cambia**. Con `@Autowired` en campo, Spring intenta asignarlo **despues** de que el objeto fue construido:

```java
@Autowired
private final MovieRepository movieRepository; // ERROR de compilacion
```

El orden de ejecucion es:

```
Con @Autowired en campo:
    1. Java llama al constructor vacio → objeto creado (movieRepository = null)
    2. Spring intenta asignar movieRepository → Java dice "ya no puedes, es final"

Con constructor:
    1. Spring llama al constructor pasando movieRepository
    2. El campo se asigna dentro del constructor → Java lo permite
    3. Objeto creado con movieRepository ya asignado y final
```

---

## Testear con @Autowired vs constructor

**Con @Autowired en campo → NO puedes hacer esto:**

```java
MovieRepository mockRepo = mock(MovieRepository.class);
MovieService service = new MovieService(); // el campo queda null
service.getAll(); // NullPointerException porque movieRepository es null
```

Para testear con `@Autowired` en campo necesitas levantar el contexto de Spring entero, lo cual es lento y complejo.

**Con constructor → SI puedes hacer esto:**

```java
MovieRepository mockRepo = mock(MovieRepository.class);
MovieMapper mockMapper = mock(MovieMapper.class);

MovieService service = new MovieService(mockRepo, mockMapper);
// El objeto esta listo para testear, sin Spring
service.getAll(); // funciona perfecto
```

El constructor hace que las dependencias sean **obligatorias y visibles** — no puedes crear el objeto sin pasarlas.

---

## Si tuvieras mas de un constructor

Necesitarias `@Autowired` para decirle a Spring cual usar:

```java
@Service
public class MovieService {

    private final MovieRepository movieRepository;
    private final MovieMapper movieMapper;

    @Autowired // necesario porque hay mas de uno
    public MovieService(MovieRepository movieRepository, MovieMapper movieMapper) {
        this.movieRepository = movieRepository;
        this.movieMapper = movieMapper;
    }

    // Constructor para tests (sin mapper por ejemplo)
    public MovieService(MovieRepository movieRepository) {
        this.movieRepository = movieRepository;
        this.movieMapper = null;
    }
}
```

Sin `@Autowired`, Spring no sabria cual de los dos constructores usar y lanzaria un error al arrancar. Con un solo constructor lo infiere solo, con varios necesita que se lo indiques.
