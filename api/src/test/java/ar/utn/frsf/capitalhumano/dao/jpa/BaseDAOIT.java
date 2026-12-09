package ar.utn.frsf.capitalhumano.dao.jpa;

import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.util.TimeZone;

/**
 * Base de los tests de integracion de los DAO: un PostgreSQL 16 de verdad (Testcontainers) cargado
 * con db/schema.sql y db/seed.sql, el mismo que levanta el docker-compose.
 * El contenedor se arranca una sola vez y lo comparten todas las clases (el contexto de Spring tambien).
 * Cada test corre en una transaccion que se deshace al final, asi el seed queda igual para el siguiente.
 * Sin Docker estos tests se saltean y la compilacion sigue igual.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
abstract class BaseDAOIT {

    // hora argentina como el backend. Con mvnw ya viene del pom (user.timezone); esto es por si se corren
    // desde el IDE en un Windows con la zona America/Buenos_Aires, que el postgres:16 no reconoce
    static {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Argentina/Buenos_Aires"));
    }

    static final PostgreSQLContainer BASE = new PostgreSQLContainer("postgres:16")
            .withDatabaseName("capitalhumano")
            .withEnv("TZ", "America/Argentina/Buenos_Aires")
            .withEnv("PGTZ", "America/Argentina/Buenos_Aires")
            .withCopyFileToContainer(MountableFile.forHostPath("../db/schema.sql"), "/docker-entrypoint-initdb.d/01-schema.sql")
            .withCopyFileToContainer(MountableFile.forHostPath("../db/seed.sql"), "/docker-entrypoint-initdb.d/02-seed.sql");

    // se arranca recien aca (y no con @Container) para que todas las clases usen el mismo contenedor
    @DynamicPropertySource
    static void base(DynamicPropertyRegistry r) {
        BASE.start();
        r.add("spring.datasource.url", BASE::getJdbcUrl);
        r.add("spring.datasource.username", BASE::getUsername);
        r.add("spring.datasource.password", BASE::getPassword);
    }

    @Autowired
    protected EntityManager em;
}
