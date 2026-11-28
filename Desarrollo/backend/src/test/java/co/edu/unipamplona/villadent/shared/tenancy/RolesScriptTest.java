package co.edu.unipamplona.villadent.shared.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

class RolesScriptTest {

    @Test
    @DisplayName("CP-RF14-16: create-roles.sql runs twice as a non-superuser database owner")
    void aManagedDatabaseOwnerCanRunTheRolesScript() throws Exception {
        try (PostgreSQLContainer postgres =
                new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"))) {
            postgres.start();
            postgres.copyFileToContainer(
                    MountableFile.forHostPath(Path.of("scripts/db/create-roles.sql")), "/tmp/create-roles.sql");
            psql(postgres, postgres.getUsername(), "-c",
                    "CREATE ROLE owner1 LOGIN PASSWORD 'o' NOSUPERUSER CREATEROLE BYPASSRLS",
                    "-c", "ALTER SCHEMA public OWNER TO owner1");

            for (int run = 0; run < 2; run++) {
                ExecResult result = psql(postgres, "owner1",
                        "-v", "app_password=a", "-v", "platform_password=p", "-f", "/tmp/create-roles.sql");
                assertThat(result.getExitCode()).as(result.getStderr()).isZero();
            }
        }
    }

    private ExecResult psql(PostgreSQLContainer postgres, String user, String... args) throws Exception {
        String[] base = {"psql", "-v", "ON_ERROR_STOP=1", "-U", user, "-d", postgres.getDatabaseName()};
        String[] command = java.util.Arrays.copyOf(base, base.length + args.length);
        System.arraycopy(args, 0, command, base.length, args.length);
        return postgres.execInContainer(command);
    }
}
