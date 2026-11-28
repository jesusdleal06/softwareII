package co.edu.unipamplona.villadent.modules.patients.application;

import co.edu.unipamplona.villadent.modules.patients.domain.model.Patient;
import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivers.NormalizePhoneUseCase;
import co.edu.unipamplona.villadent.modules.patients.domain.ports.drivens.ClinicCountryPort;

public class NormalizePhoneService implements NormalizePhoneUseCase {

    private final ClinicCountryPort countries;

    public NormalizePhoneService(ClinicCountryPort countries) {
        this.countries = countries;
    }

    @Override
    public String normalize(String phone) {
        return Patient.normalizePhone(phone, countries.countryCode());
    }
}
