package co.edu.unipamplona.villadent.support;

import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Integration tests build their fixtures through the public use cases, outside any
 * HTTP request, so they must select the clinic exactly like the seeders do. This
 * extension selects Villadent for the test and clears it afterwards; requests made
 * by the test still resolve their own clinic and restore this one.
 */
public class ClinicOneTenantExtension implements BeforeEachCallback, AfterEachCallback {

    @Override
    public void beforeEach(ExtensionContext context) {
        TenantContext.set(TenantContext.DEFAULT_CLINIC_ID);
    }

    @Override
    public void afterEach(ExtensionContext context) {
        TenantContext.clear();
    }
}
