package co.edu.unipamplona.villadent.shared.tenancy;

import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.FindClinicBySlugUseCase;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;

@Configuration
public class TenancyConfiguration {

    /** Spring Security's filter chain runs at -100; tenancy must run right after it. */
    private static final int TENANT_FILTER_ORDER = -90;

    @Bean
    @Primary
    public PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
        JpaTransactionManager transactionManager = new TenantAwareJpaTransactionManager(entityManagerFactory);
        transactionManager.afterPropertiesSet();
        return transactionManager;
    }

    @Bean
    public TenantResolutionFilter tenantResolutionFilter(
            FindClinicBySlugUseCase findClinicBySlug,
            @Value("${app.platform.domain:}") String platformDomain,
            @Value("${app.platform.admin-domain:}") String platformAdminDomain,
            @Value("${app.tenancy.default-slug:villadent}") String defaultClinicSlug,
            @Value("${app.platform.reserved-hosts:}") String reservedHosts) {
        return new TenantResolutionFilter(
                findClinicBySlug,
                platformDomain,
                platformAdminDomain,
                defaultClinicSlug,
                ReservedHosts.resolve(reservedHosts));
    }

    @Bean
    public FilterRegistrationBean<TenantResolutionFilter> tenantResolutionFilterRegistration(
            TenantResolutionFilter tenantResolutionFilter) {
        FilterRegistrationBean<TenantResolutionFilter> registration =
                new FilterRegistrationBean<>(tenantResolutionFilter);
        registration.setOrder(TENANT_FILTER_ORDER);
        return registration;
    }
}
