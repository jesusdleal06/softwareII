package co.edu.unipamplona.villadent.modules.users.domain.ports.drivers;

import co.edu.unipamplona.villadent.modules.users.domain.model.Role;
import java.util.List;

public interface ListPlatformStaffUseCase {

    List<Member> list(Long clinicId);

    record Member(Long id, String name, String email, Role role, boolean active) {}
}
