package co.edu.unipamplona.villadent.modules.users.infrastructure.persistence;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ListPlatformStaffUseCase;
import co.edu.unipamplona.villadent.modules.users.domain.ports.drivens.UserRepository;
import co.edu.unipamplona.villadent.shared.error.NotFoundException;
import co.edu.unipamplona.villadent.shared.tenancy.TenantContext;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PlatformStaffListAdapter implements ListPlatformStaffUseCase {

    private final JdbcTemplate platformJdbc;
    private final UserRepository users;

    public PlatformStaffListAdapter(
            @Qualifier("platformJdbcTemplate") JdbcTemplate platformJdbc, UserRepository users) {
        this.platformJdbc = platformJdbc;
        this.users = users;
    }

    @Override
    public List<Member> list(Long clinicId) {
        boolean clinicExists = Boolean.TRUE.equals(platformJdbc.queryForObject(
                "select exists(select 1 from clinicas where id_clinica = ?)",
                Boolean.class, clinicId));
        if (!clinicExists) {
            throw new NotFoundException("No se encontró la clínica.");
        }
        return TenantContext.callWith(clinicId, () -> users.findAll().stream()
                .map(user -> new Member(user.id(), user.name(), user.email(), user.role(), user.isActive()))
                .toList());
    }
}
