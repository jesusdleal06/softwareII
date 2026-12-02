package co.edu.unipamplona.villadent.modules.staff.infrastructure.web;

import co.edu.unipamplona.villadent.modules.users.domain.ports.drivers.ListPlatformStaffUseCase.Member;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(config = CentralMapperConfig.class)
public interface PlatformStaffWebMapper {

    PlatformStaffResponse toResponse(Member member);
}
