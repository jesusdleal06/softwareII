package co.edu.unipamplona.villadent.modules.patients.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PatientPersistenceAdapterTest {

    private final PatientJpaRepository patients = mock(PatientJpaRepository.class);

    private final PatientPersistenceAdapter adapter =
            new PatientPersistenceAdapter(patients, new PatientPersistenceMapperImpl());

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
        TenantContext.endRequest();
    }

    @Test
    @DisplayName("createIfAbsent fails closed when the request has no clinic")
    void createIfAbsentFailsClosedWithoutClinic() {
        TenantContext.clear();
        TenantContext.beginRequest();

        assertThatThrownBy(() -> adapter.createIfAbsent("Paciente de prueba", "3001234567"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("No hay una clínica en el contexto.");

        verifyNoInteractions(patients);
    }
}
