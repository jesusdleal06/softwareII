package co.edu.unipamplona.villadent.modules.clinics.infrastructure.web;

import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicBranding;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicDaySchedule;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicShift;
import co.edu.unipamplona.villadent.modules.clinics.domain.model.ClinicSlug;
import co.edu.unipamplona.villadent.modules.clinics.domain.ports.drivers.GetPublicClinicProfileUseCase.PublicClinicProfile;
import co.edu.unipamplona.villadent.shared.config.CentralMapperConfig;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = CentralMapperConfig.class)
public interface ClinicWebMapper {

    DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    @Mapping(target = "slug", source = "clinic.slug")
    @Mapping(target = "name", source = "clinic.name")
    @Mapping(target = "shortName", source = "clinic.shortName")
    @Mapping(target = "address", source = "clinic.address")
    @Mapping(target = "phone", source = "clinic.phone")
    @Mapping(target = "whatsapp", source = "clinic.phone")
    @Mapping(target = "timeZone", source = "clinic.timeZone")
    @Mapping(target = "countryCode", source = "clinic.countryCode")
    @Mapping(target = "schedule", source = "schedule.days")
    @Mapping(target = "branding", source = "branding")
    @Mapping(target = "privacyPolicy", source = "privacyPolicy")
    PublicClinicResponse toResponse(PublicClinicProfile profile);

    ScheduleDayResponse toDayResponse(ClinicDaySchedule day);

    ShiftResponse toShiftResponse(ClinicShift shift);

    BrandingResponse toBrandingResponse(ClinicBranding branding);

    default String toSlug(ClinicSlug slug) {
        return slug == null ? null : slug.value();
    }

    default String format(LocalTime time) {
        return time == null ? null : time.format(TIME_FORMAT);
    }
}
