package co.edu.unipamplona.villadent.modules.assistants.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import co.edu.unipamplona.villadent.TestcontainersConfiguration;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * V26 sobre una base que ya tiene auxiliares: un nombre de una palabra deja el apellido nulo,
 * uno largo reparte lo de en medio en el segundo nombre y una cuenta desactivada nace con el
 * perfil desactivado (S1, S2). V31 deja a toda auxiliar existente con el cargo por defecto (S1).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "app.bootstrap-admin.enabled=false")
class AssistantMigrationBackfillIntegrationTest {

    @Autowired JdbcTemplate db;
    @Autowired PostgreSQLContainer postgres;

    @Test
    @DisplayName("V31: every backfilled assistant starts with the default position")
    void backfillsDefaultPosition() {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas("probe_position")
                .target(MigrationVersion.fromVersion("23"))
                .load()
                .migrate();
        db.update("""
                INSERT INTO probe_position.usuarios (nombre, correo, password_hash, id_rol, id_clinica)
                SELECT legacy.nombre, legacy.correo, 'unused', role.id_rol, 1
                FROM (VALUES ('Ana María Pérez Ruiz', 'ana@position.test'),
                             ('Sara Rueda', 'sara@position.test'),
                             ('Lucía Gómez Rojas', 'lucia@position.test')) AS legacy (nombre, correo)
                CROSS JOIN probe_position.roles AS role
                WHERE role.nombre_rol = 'AUXILIAR'
                """);

        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas("probe_position")
                .target(MigrationVersion.fromVersion("31"))
                .load()
                .migrate();

        assertThat(db.queryForList("SELECT cargo FROM probe_position.auxiliares", String.class))
                .containsExactly("Auxiliar administrativa", "Auxiliar administrativa", "Auxiliar administrativa");
    }

    @Test
    @DisplayName("V26: backfills one-token, five-token and deactivated assistant accounts")
    void backfillsEdgeCases() {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas("probe_assistants")
                .target(MigrationVersion.fromVersion("23"))
                .load()
                .migrate();
        db.update("""
                INSERT INTO probe_assistants.usuarios (nombre, correo, password_hash, id_rol, id_clinica)
                SELECT legacy.nombre, legacy.correo, 'unused', role.id_rol, 1
                FROM (VALUES ('Ana', 'ana@probe.test'),
                             ('Ana María del Carmen Pérez Ruiz', 'ana.perez@probe.test'),
                             ('  Sara   Rueda ', 'sara@probe.test')) AS legacy (nombre, correo)
                CROSS JOIN probe_assistants.roles AS role
                WHERE role.nombre_rol = 'AUXILIAR'
                """);
        db.update("UPDATE probe_assistants.usuarios SET activo = false WHERE correo = 'sara@probe.test'");

        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .schemas("probe_assistants")
                .target(MigrationVersion.fromVersion("26"))
                .load()
                .migrate();

        assertThat(db.queryForList("""
                SELECT concat_ws('|', primer_nombre, segundo_nombre, primer_apellido, segundo_apellido)
                FROM probe_assistants.auxiliares ORDER BY id_auxiliar
                """, String.class))
                .containsExactly("Ana", "Ana|María del Carmen|Pérez|Ruiz", "Sara|Rueda");
        assertThat(db.queryForList("SELECT activo FROM probe_assistants.auxiliares", Boolean.class))
                .containsExactly(true, true, false);
        assertThat(db.queryForObject("""
                SELECT count(*) FROM probe_assistants.auxiliares a
                JOIN probe_assistants.usuarios u ON u.id_usuario = a.id_usuario
                WHERE u.correo = 'ana@probe.test' AND a.primer_apellido IS NULL
                """, Integer.class)).isOne();
    }
}
