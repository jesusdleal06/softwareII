package co.edu.unipamplona.villadent.shared.tenancy;

import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Declares both database pools explicitly.
 *
 * <p>Spring Boot only auto-configures one pool, and Hibernate needs an
 * unambiguous (primary) one, so the application pool is declared here with
 * {@code @Primary} and the platform pool is declared next to it.
 *
 * <ul>
 *   <li>{@code spring.datasource.*} — the application role ({@code agendapro_app})
 *       that row level security restricts to the clinic of the request.</li>
 *   <li>{@code spring.datasource.platform.*} — the platform role
 *       ({@code agendapro_platform}), which bypasses row level security. Only the
 *       adapters that must see every clinic use it: the platform login, the
 *       platform user administration, the per-IP verification count and the
 *       manage-link clinic lookup.</li>
 * </ul>
 *
 * <p>Each pool is built through {@link DataSourceProperties}, because the pool
 * implementation names the property {@code jdbcUrl}: binding {@code url} straight
 * onto it would be silently ignored.
 *
 * <p>The integration suite turns these pools off ({@code app.datasource.explicit-pools=false})
 * because it starts one container per application context and must point both pools
 * at that container; the property keeps that override explicit instead of relying on
 * bean definition order.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.datasource",
        name = "explicit-pools",
        havingValue = "true",
        matchIfMissing = true)
public class DataSourceConfiguration {

    @Bean
    @ConfigurationProperties("spring.datasource")
    public DataSourceProperties dataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @ConfigurationProperties("spring.datasource.platform")
    public DataSourceProperties platformDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    public DataSource dataSource(
            @Qualifier("dataSourceProperties") DataSourceProperties properties) {
        return new ClinicScopedDataSource(properties.initializeDataSourceBuilder().build());
    }

    /** Platform pool: bypasses row level security (spec section 4.3). */
    @Bean
    public DataSource platformDataSource(
            @Qualifier("platformDataSourceProperties") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().build();
    }

    /**
     * Template on the platform pool for the queries that cannot be filtered by
     * the current clinic. It is never the default {@link JdbcTemplate}.
     */
    @Bean
    public JdbcTemplate platformJdbcTemplate(
            @Qualifier("platformDataSource") DataSource platformDataSource) {
        return new JdbcTemplate(platformDataSource);
    }
}
